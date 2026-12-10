const { z } = require('zod');

exports.createAssessmentSchema = z.object({
  body: z.object({
    answers: z.array(z.number().int().min(0).max(4)).length(10)
  })
});
