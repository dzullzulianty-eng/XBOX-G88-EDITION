/*
 * HLE render scale chosen once for a native GPU session.
 * A title may issue DEVICE_RESET while running; scale changes rebuild every
 * target and can produce a visible resolution jump. Keep the first validated
 * scale for this session and apply new preferences only after backend restart.
 */
#ifndef NATIVE_HLE_RENDER_SCALE_SESSION_H
#define NATIVE_HLE_RENDER_SCALE_SESSION_H

#include "native/hle/render_scale.h"

typedef struct NcRenderScaleSession {
    uint32_t scale_half_units;
    bool locked;
} NcRenderScaleSession;

/* The candidate is side-effect free so DEVICE validation can fail safely. */
static inline uint32_t nc_render_scale_session_candidate(
    const NcRenderScaleSession *session, uint32_t requested)
{
    return session && session->locked
        ? nc_render_scale_normalize(session->scale_half_units)
        : nc_render_scale_normalize(requested);
}

/* Call only after all display and surface extents have passed validation. */
static inline void nc_render_scale_session_commit(
    NcRenderScaleSession *session, uint32_t validated_scale)
{
    if (session && !session->locked) {
        session->scale_half_units = nc_render_scale_normalize(validated_scale);
        session->locked = true;
    }
}

#endif /* NATIVE_HLE_RENDER_SCALE_SESSION_H */
