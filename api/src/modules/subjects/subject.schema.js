const { z } = require('zod');

exports.createSubjectSchema = z.object({
  body: z.object({
    name: z.string().min(1),
    color: z.string().optional(),
    difficulty: z.number().int().min(1).max(5).optional(),
    examDate: z.string().datetime().optional()
  })
});

exports.updateSubjectSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    name: z.string().min(1).optional(),
    color: z.string().optional(),
    difficulty: z.number().int().min(1).max(5).optional(),
    examDate: z.string().datetime().optional()
  })
});
