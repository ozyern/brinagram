#pragma once

#include <algorithm>
#include <cstdint>
#include <map>
#include <utility>

// Rebuilt from running requests on each scheduling pass, so cancellation,
// retries and DC migration cannot leak reservations.
class DownloadRequestBudget {
public:
    explicit DownloadRequestBudget(uint32_t limitBytes) : limit(limitBytes) {
    }

    // Never below one 1 MB window, so a single large part always fits.
    void setStepDown(uint32_t dc, uint32_t shift) {
        limits[dc] = std::max(limit >> shift, 1024u * 1024u);
    }

    void account(uint32_t dc, bool small, uint32_t bytes) {
        used[{dc, small}] += bytes;
    }

    bool acquire(uint32_t dc, bool small, uint32_t bytes) {
        if (bytes == 0) {
            return true; // Control requests must not wait behind file data.
        }
        auto &current = used[{dc, small}];
        auto stepped = limits.find(dc);
        const uint32_t dcLimit = stepped != limits.end() ? stepped->second : limit;
        if (bytes > dcLimit || current > dcLimit - bytes) {
            return false;
        }
        current += bytes;
        return true;
    }

private:
    const uint32_t limit;
    std::map<uint32_t, uint32_t> limits;
    std::map<std::pair<uint32_t, bool>, uint64_t> used;
};
