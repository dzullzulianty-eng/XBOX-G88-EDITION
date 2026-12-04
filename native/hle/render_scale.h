/*
 * hakuX native HLE — render scale representation.
 *
 * Scale values use half-units:
 *   0.5x = 1, 1x = 2, 2x = 4, 3x = 6, 4x = 8.
 *
 * This header provides conversion helpers only. It does not change
 * the active renderer or the legacy render-scale API.
 */
#ifndef NATIVE_HLE_RENDER_SCALE_H
#define NATIVE_HLE_RENDER_SCALE_H

#include <stdint.h>
#include <stdbool.h>
#include <limits.h>

#define NC_RENDER_SCALE_DENOMINATOR 2u

typedef enum NcRenderScale {
    NC_RENDER_SCALE_HALF = 1u,
    NC_RENDER_SCALE_1X   = 2u,
    NC_RENDER_SCALE_2X   = 4u,
    NC_RENDER_SCALE_3X   = 6u,
    NC_RENDER_SCALE_4X   = 8u
} NcRenderScale;

static inline bool nc_render_scale_valid(uint32_t scale)
{
    return scale == NC_RENDER_SCALE_HALF ||
           scale == NC_RENDER_SCALE_1X   ||
           scale == NC_RENDER_SCALE_2X   ||
           scale == NC_RENDER_SCALE_3X   ||
           scale == NC_RENDER_SCALE_4X;
}

/* Invalid values safely fall back to the existing 1x behavior. */
static inline uint32_t nc_render_scale_normalize(uint32_t scale)
{
    return nc_render_scale_valid(scale) ? scale : NC_RENDER_SCALE_1X;
}

/* Convert the legacy integer option (1..4) into half-units.
 * Existing scale=1 therefore remains exactly 1x.
 */
static inline uint32_t nc_render_scale_from_legacy(int scale)
{
    if (scale < 1) {
        scale = 1;
    } else if (scale > 4) {
        scale = 4;
    }

    return (uint32_t)scale * NC_RENDER_SCALE_DENOMINATOR;
}

/* Convert a guest extent to a host extent.
 * Round fractional dimensions upward and never return zero.
 */
static inline uint32_t nc_render_scale_extent(uint32_t guest_extent,
                                               uint32_t scale)
{
    const uint64_t product =
        (uint64_t)guest_extent * nc_render_scale_normalize(scale);
    uint64_t result =
        (product + NC_RENDER_SCALE_DENOMINATOR - 1u) /
        NC_RENDER_SCALE_DENOMINATOR;

    if (result == 0) {
        result = 1;
    }
    if (result > UINT32_MAX) {
        result = UINT32_MAX;
    }

    return (uint32_t)result;
}

/* Convert a guest-space boundary to host space, rounding downward. */
static inline uint32_t nc_render_scale_edge_floor(uint32_t guest_edge,
                                                   uint32_t scale)
{
    const uint64_t product =
        (uint64_t)guest_edge * nc_render_scale_normalize(scale);
    const uint64_t result =
        product / NC_RENDER_SCALE_DENOMINATOR;

    return result > UINT32_MAX ? UINT32_MAX : (uint32_t)result;
}

/* Convert a guest-space boundary to host space, rounding upward. */
static inline uint32_t nc_render_scale_edge_ceil(uint32_t guest_edge,
                                                  uint32_t scale)
{
    const uint64_t product =
        (uint64_t)guest_edge * nc_render_scale_normalize(scale);
    const uint64_t result =
        (product + NC_RENDER_SCALE_DENOMINATOR - 1u) /
        NC_RENDER_SCALE_DENOMINATOR;

    return result > UINT32_MAX ? UINT32_MAX : (uint32_t)result;
}

/*
 * Signed guest-space boundary conversion.
 *
 * HleRect coordinates may be negative before clipping. Keep the
 * calculation signed and use mathematical floor/ceil rather than
 * C's default truncation toward zero.
 */
static inline int32_t nc_render_scale_edge_floor_i32(
    int32_t guest_edge,
    uint32_t scale)
{
    const int64_t product =
        (int64_t)guest_edge * nc_render_scale_normalize(scale);
    int64_t result = product / NC_RENDER_SCALE_DENOMINATOR;

    if (product < 0 && product % NC_RENDER_SCALE_DENOMINATOR != 0) {
        --result;
    }

    if (result < INT32_MIN) {
        result = INT32_MIN;
    } else if (result > INT32_MAX) {
        result = INT32_MAX;
    }

    return (int32_t)result;
}

static inline int32_t nc_render_scale_edge_ceil_i32(
    int32_t guest_edge,
    uint32_t scale)
{
    const int64_t product =
        (int64_t)guest_edge * nc_render_scale_normalize(scale);
    int64_t result = product / NC_RENDER_SCALE_DENOMINATOR;

    if (product > 0 && product % NC_RENDER_SCALE_DENOMINATOR != 0) {
        ++result;
    }

    if (result < INT32_MIN) {
        result = INT32_MIN;
    } else if (result > INT32_MAX) {
        result = INT32_MAX;
    }

    return (int32_t)result;
}

/* Convert a host-space coordinate back to guest space, rounding down. */
static inline uint32_t nc_render_scale_to_guest(uint32_t host_coord,
                                                uint32_t scale)
{
    const uint32_t normalized = nc_render_scale_normalize(scale);
    const uint64_t result =
        ((uint64_t)host_coord * NC_RENDER_SCALE_DENOMINATOR) /
        normalized;

    return result > UINT32_MAX ? UINT32_MAX : (uint32_t)result;
}

#endif /* NATIVE_HLE_RENDER_SCALE_H */
