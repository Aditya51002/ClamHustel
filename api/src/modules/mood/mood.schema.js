const { z } = require('zod');

exports.createMoodSchema = z.object({
  body: z.object({
    score: z.number().int().min(1).max(5),
    tags: z.array(z.string()).optional(),
    note: z.string().optional()
  })
});

exports.getMoodsSchema = z.object({
  query: z.object({
    from: z.string().datetime().optional(),
    to: z.string().datetime().optional()
  })
});

exports.getSummarySchema = z.object({
  query: z.object({
    days: z.string().regex(/^\d+$/).transform(Number).default('7')
  })
});
