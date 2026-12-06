const { z } = require('zod');

exports.createSessionSchema = z.object({
  body: z.object({
    subjectId: z.string().length(24),
    taskId: z.string().length(24).optional(),
    date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
    startMin: z.number().int().min(0).max(1440),
    durationMin: z.number().int().positive(),
    goal: z.string().optional()
  })
});

exports.generateScheduleSchema = z.object({
  body: z.object({
    horizonDays: z.number().int().positive().default(7),
    availability: z.array(z.object({
      day: z.number().int().min(0).max(6),
      startMin: z.number().int().min(0),
      endMin: z.number().int().max(1440)
    }))
  })
});

exports.acceptScheduleSchema = z.object({
  body: z.object({
    sessions: z.array(z.object({
      subjectId: z.string().length(24),
      taskId: z.string().length(24).optional(),
      date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
      startMin: z.number().int().min(0),
      durationMin: z.number().int().positive(),
      goal: z.string().optional()
    }))
  })
});
