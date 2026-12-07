const { z } = require('zod');

exports.completeExerciseSchema = z.object({
  body: z.object({
    type: z.enum(['breathing', 'grounding']),
    pattern: z.string().trim().min(1).max(80).optional(),
    cyclesCompleted: z.number().int().min(0).max(50).optional(),
    durationSec: z.number().int().min(0).max(3600).optional(),
    completed: z.boolean(),
    clientEventId: z.string().trim().min(1).max(120).optional()
  })
});
