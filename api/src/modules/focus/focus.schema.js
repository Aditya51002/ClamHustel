const { z } = require('zod');

exports.startSessionSchema = z.object({
  body: z.object({
    mode: z.enum(['normal', 'strict']).default('normal'),
    plannedMin: z.number().int().min(1).max(1440),
    startedAt: z.string().datetime(),
    themeId: z.string().max(64).optional(),
    subjectId: z.string().max(64).optional(),
    taskName: z.string().max(120).optional(),
    plannedSessionId: z.string().regex(/^[0-9a-fA-F]{24}$/, 'Invalid ObjectId').nullable().optional()
  })
});

exports.endSessionSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    completed: z.boolean(),
    actualMin: z.number().int().min(0).max(1440)
  })
});

exports.batchDistractionsSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    attempts: z.array(z.object({
      eventId: z.string().min(1).max(128).optional(),
      packageName: z.string().min(1),
      appLabel: z.string().min(1),
      at: z.string().datetime()
    })).max(200)
  })
});

exports.getStatsSchema = z.object({
  query: z.object({
    days: z.string().regex(/^\d+$/).transform(v => Math.min(90, Math.max(1, Number(v)))).default('7')
  })
});
