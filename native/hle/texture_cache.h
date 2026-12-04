/*
 * hakuX HLE — small, deterministic helper for avoiding redundant texture
 * uploads when a title resubmits the same object and payload.
 */
#ifndef NATIVE_HLE_TEXTURE_CACHE_H
#define NATIVE_HLE_TEXTURE_CACHE_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

static inline uint64_t nc_texture_content_hash(const void *data, size_t size)
{
    const uint8_t *bytes = (const uint8_t *)data;
    uint64_t hash = UINT64_C(14695981039346656037);
    for (size_t i = 0; i < size; i++) {
        hash ^= bytes[i];
        hash *= UINT64_C(1099511628211);
    }
    /* Include length so trailing-zero extensions cannot share a cache key. */
    hash ^= (uint64_t)size;
    hash *= UINT64_C(1099511628211);
    return hash;
}

static inline bool nc_texture_cache_hit(bool enabled, bool valid,
                                        uint32_t cached_len, uint64_t cached_hash,
                                        uint32_t incoming_len, uint64_t incoming_hash)
{
    return enabled && valid && cached_len == incoming_len &&
           cached_hash == incoming_hash;
}

#endif
