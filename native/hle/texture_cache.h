/*
 * hakuX HLE — small, deterministic helper for avoiding redundant texture
 * uploads when a title resubmits the same object and payload.
 */
#ifndef NATIVE_HLE_TEXTURE_CACHE_H
#define NATIVE_HLE_TEXTURE_CACHE_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

/* Compute a tightly packed texture upload size without overflowing the
 * command's 32-bit arena length. block_width/height are 1x1 for ordinary
 * texels and 4x4 for BC/DXT blocks. Mip dimensions clamp to one texel. */
static inline bool nc_texture_upload_size(uint32_t width, uint32_t height, uint32_t depth,
                                          uint32_t levels, uint32_t faces,
                                          uint32_t block_width, uint32_t block_height,
                                          uint32_t block_bytes, uint64_t *out_bytes)
{
    if (!out_bytes || !width || !height || !depth || !levels ||
        (faces != 1 && faces != 6) || !block_width || !block_height || !block_bytes ||
        (faces == 6 && (width != height || depth != 1))) {
        return false;
    }

    uint32_t max_dim = width > height ? width : height;
    if (depth > max_dim) {
        max_dim = depth;
    }
    uint32_t max_levels = 1;
    while (max_dim > 1) {
        max_dim >>= 1;
        max_levels++;
    }
    if (levels > max_levels) {
        return false;
    }

    uint64_t total = 0;
    for (uint32_t face = 0; face < faces; face++) {
        for (uint32_t level = 0; level < levels; level++) {
            const uint32_t w = width >> level ? width >> level : 1;
            const uint32_t h = height >> level ? height >> level : 1;
            const uint32_t d = depth >> level ? depth >> level : 1;
            const uint64_t blocks_x = w / block_width + (w % block_width != 0);
            const uint64_t blocks_y = h / block_height + (h % block_height != 0);
            if (blocks_x > UINT64_MAX / block_bytes) {
                return false;
            }
            const uint64_t row_bytes = blocks_x * block_bytes;
            if (blocks_y && row_bytes > UINT64_MAX / blocks_y) {
                return false;
            }
            uint64_t level_bytes = row_bytes * blocks_y;
            if (d && level_bytes > UINT64_MAX / d) {
                return false;
            }
            level_bytes *= d;
            if (total > UINT64_MAX - level_bytes) {
                return false;
            }
            total += level_bytes;
        }
    }
    if (!total || total > UINT32_MAX) {
        return false;
    }
    *out_bytes = total;
    return true;
}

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
    return enabled && valid && incoming_len != 0 && cached_len == incoming_len &&
           cached_hash == incoming_hash;
}

#endif
