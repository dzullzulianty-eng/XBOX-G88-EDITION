/*
 * hakuX Android presenter — map Xbox standard-definition framebuffer aspect
 * to its display aspect. Xbox 480i/576i modes use non-square pixels, so a
 * 3:2/5:4 buffer is not a 3:2/5:4 physical picture.
 */
#ifndef NATIVE_APP_PRESENT_ASPECT_H
#define NATIVE_APP_PRESENT_ASPECT_H

#include <stdbool.h>
#include <stdint.h>

static inline float nc_present_auto_aspect(uint32_t width, uint32_t height, bool widescreen)
{
    if (!width || !height) {
        return 4.0f / 3.0f;
    }

    const float aspect = (float)width / (float)height;
    if (widescreen && aspect < 1.6f) {
        return 16.0f / 9.0f;
    }

    if (!widescreen &&
        ((aspect >= 1.45f && aspect <= 1.55f) ||
         (aspect >= 1.20f && aspect <= 1.30f))) {
        return 4.0f / 3.0f;
    }

    return aspect;
}

#endif
