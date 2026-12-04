#include "native/hle/render_scale_session.h"
#include "hle_test.h"

static void test_first_valid_scale_is_locked_for_session(void)
{
    NcRenderScaleSession session = {0};

    /* A candidate must not lock the session before Vulkan extent validation. */
    HT_EQ_U32(nc_render_scale_session_candidate(&session, NC_RENDER_SCALE_HALF),
              NC_RENDER_SCALE_HALF);
    HT_CHECK(!session.locked);

    /* The first validated DEVICE_CREATE commits 0.5x. */
    nc_render_scale_session_commit(&session, NC_RENDER_SCALE_HALF);
    HT_CHECK(session.locked);
    HT_EQ_U32(session.scale_half_units, NC_RENDER_SCALE_HALF);

    /* A game DEVICE_RESET or late thermal request cannot change it. */
    HT_EQ_U32(nc_render_scale_session_candidate(&session, NC_RENDER_SCALE_2X),
              NC_RENDER_SCALE_HALF);
    nc_render_scale_session_commit(&session, NC_RENDER_SCALE_2X);
    HT_EQ_U32(session.scale_half_units, NC_RENDER_SCALE_HALF);
}

static void test_session_uses_first_validated_candidate(void)
{
    NcRenderScaleSession session = {0};
    const uint32_t first = nc_render_scale_session_candidate(&session, NC_RENDER_SCALE_1X);
    nc_render_scale_session_commit(&session, first);

    HT_EQ_U32(nc_render_scale_session_candidate(&session, NC_RENDER_SCALE_4X),
              NC_RENDER_SCALE_1X);
}

static void test_invalid_request_falls_back_safely(void)
{
    NcRenderScaleSession session = {0};
    HT_EQ_U32(nc_render_scale_session_candidate(&session, 99u), NC_RENDER_SCALE_1X);
}

int main(void)
{
    HT_RUN(test_first_valid_scale_is_locked_for_session);
    HT_RUN(test_session_uses_first_validated_candidate);
    HT_RUN(test_invalid_request_falls_back_safely);
    HT_DONE();
}
