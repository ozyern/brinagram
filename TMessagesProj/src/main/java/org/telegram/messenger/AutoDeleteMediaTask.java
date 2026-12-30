package org.telegram.messenger;

import static org.telegram.messenger.CacheByChatsController.KEEP_MEDIA_TYPE_STORIES;

import android.os.SystemClock;
import android.util.SparseArray;



import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class AutoDeleteMediaTask {

    public static Set<String> usingFilePaths = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private static final long TRIM_INTERVAL_MS = 15 * 60 * 1000;
    private static final long RECENT_MS = 10 * 60 * 1000;
    private static long lastTrimTime = -TRIM_INTERVAL_MS;

    public static void trimWhenIdle() {
        if (limitBytes() == Long.MAX_VALUE || SystemClock.elapsedRealtime() - lastTrimTime < TRIM_INTERVAL_MS) {
            return;
        }
        lastTrimTime = SystemClock.elapsedRealtime();
        Utilities.cacheClearQueue.postRunnable(() -> {
            final ArrayList<CacheByChatsController> controllers = new ArrayList<>();
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (UserConfig.getInstance(account).isClientActivated()) {
                    controllers.add(UserConfig.getInstance(account).getMessagesController().getCacheByChatsController());
                }
            }
            trimToLimit(ImageLoader.getInstance().createMediaPaths(), controllers);
        });
    }

    private static long limitBytes() {
        final int gigabytes = SharedConfig.getPreferences().getInt("cache_limit", Integer.MAX_VALUE);
        return gigabytes == Integer.MAX_VALUE ? Long.MAX_VALUE : gigabytes * 1000L * 1024L * 1024L;
    }

    private static int trimToLimit(SparseArray<File> paths, ArrayList<CacheByChatsController> controllers) {
        final long limit = limitBytes();
        if (limit == Long.MAX_VALUE) {
            return 0;
        }
        long total = 0;
        for (int a = 0; a < paths.size(); a++) {
            total += Utilities.getDirSize(paths.valueAt(a).getAbsolutePath(), 0, true);
        }
        if (total <= limit) {
            return 0;
        }
        final ArrayList<FileInfoInternal> files = new ArrayList<>();
        for (int a = 0; a < paths.size(); a++) {
            fillFilesRecursive(paths.valueAt(a), files);
        }
        for (CacheByChatsController controller : controllers) {
            controller.lookupFiles(files);
        }
        Collections.sort(files, (a, b) -> Long.compare(a.lastUsageDate, b.lastUsageDate));
        final long recent = System.currentTimeMillis() - RECENT_MS;
        int skipped = 0;
        for (FileInfoInternal info : files) {
            if (total <= limit) {
                break;
            }
            if (info.keepMedia == CacheByChatsController.KEEP_MEDIA_FOREVER || usingFilePaths.contains(info.file.getAbsolutePath()) || info.file.lastModified() > recent) {
                continue;
            }
            if (info.lastUsageDate <= 0) {
                skipped++;
                continue;
            }
            final long size = info.file.length();
            if (info.file.delete()) {
                total -= size;
            }
        }
        return skipped;
    }

    public static void run() {
        int time = (int) (System.currentTimeMillis() / 1000);
        if (Math.abs(time - SharedConfig.lastKeepMediaCheckTime) < 24 * 60 * 60) {
            return;
        }
        SharedConfig.lastKeepMediaCheckTime = time;
        File cacheDir = FileLoader.checkDirectory(FileLoader.MEDIA_DIR_CACHE);

        Utilities.cacheClearQueue.postRunnable(() -> {
            long startTime = System.currentTimeMillis();
            if (BuildVars.LOGS_ENABLED) {
                FileLog.d("checkKeepMedia start task");
            }
            boolean hasExceptions = false;
            ArrayList<CacheByChatsController> cacheByChatsControllers = new ArrayList<>();
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (UserConfig.getInstance(account).isClientActivated()) {
                    CacheByChatsController cacheByChatsController = UserConfig.getInstance(account).getMessagesController().getCacheByChatsController();
                    cacheByChatsControllers.add(cacheByChatsController);
                    if (cacheByChatsController.getKeepMediaExceptionsByDialogs().size() > 0) {
                        hasExceptions = true;
                    }
                }
            }

            int[] keepMediaByTypes = new int[4];
            boolean allKeepMediaTypesForever = true;
            long keepMediaMinSeconds = Long.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                keepMediaByTypes[i] = SharedConfig.getPreferences().getInt("keep_media_type_" + i, CacheByChatsController.getDefault(i));
                if (keepMediaByTypes[i] != CacheByChatsController.KEEP_MEDIA_FOREVER) {
                    allKeepMediaTypesForever = false;
                }
                long days = CacheByChatsController.getDaysInSeconds(keepMediaByTypes[i]);
                if (days < keepMediaMinSeconds) {
                    keepMediaMinSeconds = days;
                }
            }
            if (hasExceptions) {
                allKeepMediaTypesForever = false;
            }
            int autoDeletedFiles = 0;
            long autoDeletedFilesSize = 0;

            int skippedFiles = 0;

            //if (!allKeepMediaTypesForever) {
                //long currentTime = time - 60 * 60 * 24 * days;
                final SparseArray<File> paths = ImageLoader.getInstance().createMediaPaths();
                for (int a = 0; a < paths.size(); a++) {
                    if (allKeepMediaTypesForever && (paths.keyAt(a) == FileLoader.MEDIA_DIR_AUDIO || paths.keyAt(a) == FileLoader.MEDIA_DIR_DOCUMENT)) {
                        continue;
                    }
                    boolean isCacheDir = false;
                    if (paths.keyAt(a) == FileLoader.MEDIA_DIR_CACHE) {
                        isCacheDir = true;
                    }
                    File dir = paths.valueAt(a);
                    try {
                        File[] files = dir.listFiles();
                        ArrayList<CacheByChatsController.KeepMediaFile> keepMediaFiles = new ArrayList<>();
                        if (files != null) {
                            for (int i = 0; i < files.length; i++) {
                                if (files[i].isDirectory() || usingFilePaths.contains(files[i].getAbsolutePath())) {
                                    continue;
                                }
                                keepMediaFiles.add(new CacheByChatsController.KeepMediaFile(files[i]));
                            }
                        }
                        for (int i = 0; i < cacheByChatsControllers.size(); i++) {
                            cacheByChatsControllers.get(i).lookupFiles(keepMediaFiles);
                        }
                        for (int i = 0; i < keepMediaFiles.size(); i++) {
                            CacheByChatsController.KeepMediaFile file = keepMediaFiles.get(i);
                            long timeLocal;
                            if (file.isStory) {
                                long seconds = CacheByChatsController.getDaysInSeconds(keepMediaByTypes[KEEP_MEDIA_TYPE_STORIES]);
                                timeLocal = time - seconds;
                            } else {
                                if (file.keepMedia == CacheByChatsController.KEEP_MEDIA_FOREVER) {
                                    continue;
                                }
                                long seconds;
                                if (file.keepMedia >= 0) {
                                    seconds = CacheByChatsController.getDaysInSeconds(file.keepMedia);
                                } else if (file.dialogType >= 0) {
                                    seconds = CacheByChatsController.getDaysInSeconds(keepMediaByTypes[file.dialogType]);
                                } else if (isCacheDir) {
                                    continue;
                                } else {
                                    seconds = keepMediaMinSeconds;
                                }
                                if (seconds == Long.MAX_VALUE) {
                                    continue;
                                }

                                timeLocal = time - seconds;
                            }
                            long lastUsageTime = Utilities.getLastUsageFileTime(file.file.getAbsolutePath());
                            boolean needDelete = lastUsageTime > 316000000 && lastUsageTime < timeLocal && !usingFilePaths.contains(file.file.getPath());
                            if (needDelete) {
                                try {
                                    if (BuildVars.LOGS_ENABLED) {
                                        autoDeletedFiles++;
                                        autoDeletedFilesSize += file.file.length();
                                    }
                                    if (BuildVars.DEBUG_PRIVATE_VERSION) {
                                        FileLog.d("delete file " + file.file.getPath() + " last_usage_time=" + lastUsageTime + " time_local=" + timeLocal + " story=" + file.isStory);
                                    }
                                    file.file.delete();
                                } catch (Exception exception) {
                                    FileLog.e(exception);
                                }
                            }
                        }
                    } catch (Throwable e) {
                        FileLog.e(e);
                    }
                }
            //}

            skippedFiles += trimToLimit(paths, cacheByChatsControllers);

            File stickersPath = new File(cacheDir, "acache");
            if (stickersPath.exists()) {
                long currentTime = time - 60 * 60 * 24;
                try {
                    Utilities.clearDir(stickersPath.getAbsolutePath(), 0, currentTime, false);
                } catch (Throwable e) {
                    FileLog.e(e);
                }
            }
            MessagesController.getGlobalMainSettings().edit()
                    .putInt("lastKeepMediaCheckTime", SharedConfig.lastKeepMediaCheckTime)
                    .apply();

            if (BuildVars.LOGS_ENABLED) {
                FileLog.d("checkKeepMedia task end time " + (System.currentTimeMillis() - startTime) + " auto deleted info: files " + autoDeletedFiles + " size " + AndroidUtilities.formatFileSize(autoDeletedFilesSize) + " unknownTimeFiles " + skippedFiles);
            }
        });
    }

    private static void fillFilesRecursive(final File fromFolder, ArrayList<FileInfoInternal> fileInfoList) {
        if (fromFolder == null) {
            return;
        }
        File[] files = fromFolder.listFiles();
        if (files == null) {
            return;
        }
        for (final File fileEntry : files) {
            if (fileEntry.isDirectory()) {
                fillFilesRecursive(fileEntry, fileInfoList);
            } else {
                if (fileEntry.getName().equals(".nomedia")) {
                    continue;
                }
                if (usingFilePaths.contains(fileEntry.getAbsolutePath())) {
                    continue;
                }
                fileInfoList.add(new FileInfoInternal(fileEntry));
            }
        }
    }

    private static class FileInfoInternal extends CacheByChatsController.KeepMediaFile {
        final long lastUsageDate;

        private FileInfoInternal(File file) {
            super(file);
            this.lastUsageDate = Utilities.getLastUsageFileTime(file.getAbsolutePath());
        }
    }

    public static void lockFile(File file) {
        if (file == null) {
            return;
        }
        lockFile(file.getAbsolutePath());
    }

    public static void unlockFile(File file) {
        if (file == null) {
            return;
        }
        unlockFile(file.getAbsolutePath());
    }

    public static void lockFile(String file) {
        if (file == null) {
            return;
        }
        usingFilePaths.add(file);
    }

    public static void unlockFile(String file) {
        if (file == null) {
            return;
        }
        usingFilePaths.remove(file);
    }

}
