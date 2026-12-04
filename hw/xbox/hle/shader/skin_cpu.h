/* CPU reference/implementation of NV2A fixed-function vertex skinning. */
#ifndef HW_XBOX_HLE_SHADER_SKIN_CPU_H
#define HW_XBOX_HLE_SHADER_SKIN_CPU_H

#include <stdbool.h>
#include <stdint.h>

/* Matrices are four consecutive row vectors per bone, as stored by the NV2A
 * SET_MODEL_VIEW_MATRIX and SET_INVERSE_MODEL_VIEW_MATRIX registers. Modes
 * 1/3/5 generate the last weight as 1 - sum(previous weights); modes
 * 2/4/6 consume all 2/3/4 explicit weights. No Xbox clocks or vblank state
 * are read or changed by this helper. */
bool hle_ffhw_cpu_skin_vertex(const float position[4], const float normal[3],
                              const float weights[4], uint8_t skin_mode,
                              const float model_view[4][16],
                              const float inverse_model_view[4][16],
                              float out_position[4], float out_normal[3]);

#endif
