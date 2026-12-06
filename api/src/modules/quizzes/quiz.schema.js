const { z } = require('zod');

exports.generateQuizSchema = z.object({
  body: z.object({
    subjectId: z.string().length(24),
    subjectName: z.string().min(1),
    topic: z.string().min(1),
    difficulty: z.number().int().min(1).max(5),
    count: z.number().int().positive().default(5)
  })
});

exports.submitAttemptSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    answers: z.array(z.number().int()),
    durationSec: z.number().int().positive()
  })
});
