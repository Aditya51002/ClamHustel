const { z } = require('zod');

exports.createPomodoroSchema = z.object({
  body: z.object({
    subjectId: z.string().length(24).optional(),
    taskId: z.string().length(24).optional(),
    focusMin: z.number().int().positive(),
    startedAt: z.string().datetime()
  })
});
