const { z } = require('zod');

exports.createJournalSchema = z.object({
  body: z.object({
    title: z.string().optional(),
    body: z.string().min(1),
    mood: z.string().optional()
  })
});

exports.updateJournalSchema = z.object({
  params: z.object({
    id: z.string().length(24)
  }),
  body: z.object({
    title: z.string().optional(),
    body: z.string().min(1).optional(),
    mood: z.string().optional()
  })
});

exports.getJournalsSchema = z.object({
  query: z.object({
    cursor: z.string().optional(),
    limit: z.string().regex(/^\d+$/).transform(Number).default('10')
  })
});
