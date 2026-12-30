#include <jni.h>
#include <sys/stat.h>
#include <climits>
#include <unistd.h>
#include <atomic>
#include <dirent.h>
#include <dlfcn.h>
#include <malloc.h>
#include <sched.h>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>

#include <android/log.h>
#include "breakpad/src/client/linux/handler/exception_handler.h"
#include "breakpad/src/client/linux/handler/minidump_descriptor.h"


thread_local static char buf[PATH_MAX + 1];

extern "C" JNIEXPORT jstring Java_org_telegram_messenger_Utilities_readlink(JNIEnv *env, jclass clazz, jstring path) {
    const char *fileName = env->GetStringUTFChars(path, NULL);
    ssize_t result = readlink(fileName, buf, PATH_MAX);
    jstring value = 0;
    if (result != -1) {
        buf[result] = '\0';
        value = env->NewStringUTF(buf);
    }
    env->ReleaseStringUTFChars(path, fileName);
    return value;
}

extern "C" JNIEXPORT jstring Java_org_telegram_messenger_Utilities_readlinkFd(JNIEnv *env, jclass clazz, int fd) {
    std::string path = "/proc/self/fd/";
    path += fd;
    ssize_t result = readlink(path.c_str(), buf, PATH_MAX);
    jstring value = 0;
    if (result != -1) {
        buf[result] = '\0';
        value = env->NewStringUTF(buf);
    }
    return value;
}

bool dumpCallback(const google_breakpad::MinidumpDescriptor &descriptor,
                  void *context,
                  bool succeeded) {

    __android_log_print(ANDROID_LOG_DEBUG, "tmessages",
                        "Wrote breakpad minidump at %s succeeded=%d\n", descriptor.path(),
                        succeeded);
    return false;
}

extern "C"
JNIEXPORT void JNICALL
Java_org_telegram_messenger_Utilities_setupNativeCrashesListener(JNIEnv *env, jclass clazz,
                                                                 jstring path) {
    const char *dumpPath = (char *) env->GetStringUTFChars(path, NULL);
    google_breakpad::MinidumpDescriptor descriptor(dumpPath);
    new google_breakpad::ExceptionHandler(descriptor, NULL, dumpCallback, NULL, true, -1);
    env->ReleaseStringUTFChars(path, dumpPath);
}

static long maxFrequency(int core) {
    char path[96];
    snprintf(path, sizeof(path), "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq", core);
    FILE *file = fopen(path, "r");
    long frequency = 0;
    if (file != nullptr) {
        if (fscanf(file, "%ld", &frequency) != 1) {
            frequency = 0;
        }
        fclose(file);
    }
    return frequency;
}

static bool chooseCores(cpu_set_t &cores, bool fastOnly) {
    const int count = (int) sysconf(_SC_NPROCESSORS_CONF);
    long slowest = LONG_MAX;
    for (int i = 0; i < count; i++) {
        const long frequency = maxFrequency(i);
        if (frequency <= 0) {
            return false;
        }
        slowest = frequency < slowest ? frequency : slowest;
    }
    CPU_ZERO(&cores);
    for (int i = 0; i < count; i++) {
        if (!fastOnly || maxFrequency(i) > slowest) {
            CPU_SET(i, &cores);
        }
    }
    return CPU_COUNT(&cores) >= 2;
}

static cpu_set_t fastCores, allCores;
static std::atomic<bool> coresKnown(false);
static std::atomic<int> renderThread(0);

extern "C"
JNIEXPORT void JNICALL
Java_org_telegram_messenger_RenderCores_place(JNIEnv *env, jclass clazz, jboolean fastOnly) {
    const int renderer = renderThread.load(std::memory_order_acquire);
    if (renderer > 0) {
        const cpu_set_t &cores = fastOnly ? fastCores : allCores;
        sched_setaffinity(0, sizeof(cpu_set_t), &cores);
        sched_setaffinity(renderer, sizeof(cpu_set_t), &cores);
    }
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_org_telegram_messenger_RenderCores_prepare(JNIEnv *env, jclass clazz) {
    if (!coresKnown.load(std::memory_order_acquire)) {
        if (!chooseCores(fastCores, true) || !chooseCores(allCores, false)) {
            return JNI_FALSE;
        }
        coresKnown.store(true, std::memory_order_release);
    }
    DIR *tasks = opendir("/proc/self/task");
    if (tasks == nullptr) {
        return JNI_FALSE;
    }
    while (dirent *task = readdir(tasks)) {
        const int tid = atoi(task->d_name);
        char path[64], name[32] = {0};
        snprintf(path, sizeof(path), "/proc/self/task/%d/comm", tid);
        FILE *file = tid > 0 ? fopen(path, "r") : nullptr;
        if (file == nullptr) {
            continue;
        }
        if (fgets(name, sizeof(name), file) != nullptr && strncmp(name, "RenderThread", 12) == 0) {
            renderThread.store(tid, std::memory_order_release);
        }
        fclose(file);
    }
    closedir(tasks);
    return renderThread.load(std::memory_order_acquire) > 0;
}

extern "C"
JNIEXPORT void JNICALL
Java_org_telegram_messenger_MemoryTrimmer_returnFreePages(JNIEnv *env, jclass clazz) {
    typedef int (*Mallopt)(int, int);
    static const auto option = (Mallopt) dlsym(RTLD_DEFAULT, "mallopt");
    if (option != nullptr) {
        option(M_PURGE, 0);
    }
}
