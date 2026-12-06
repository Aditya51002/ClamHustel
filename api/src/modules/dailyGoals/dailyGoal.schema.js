const { z } = require('zod');

exports.updateGoalSchema = z.object({
  body: z.object({
    targetMin: z.number().int().positive().optional()
  })
});
