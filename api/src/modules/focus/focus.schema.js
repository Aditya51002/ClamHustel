const { z } = require('zod');

exports.startSessionSchema = z.object({
  body: z.object({
    mode: z.enum(['normal', 'strict']).default('normal'),
    plannedMin: z.number().int().positive(),
    startedAt: z.string().datetime(),
    themeId: z.string().optional()
  })
});

exports.endSessionSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    completed: z.boolean(),
    actualMin: z.number().int().nonnegative()
  })
});

exports.batchDistractionsSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    attempts: z.array(z.object({
      packageName: z.string().min(1),
      appLabel: z.string().min(1),
      at: z.string().datetime()
    }))
  })
});

exports.getStatsSchema = z.object({
  query: z.object({
    days: z.string().regex(/^\d+$/).transform(Number).default('7')
  })
});
