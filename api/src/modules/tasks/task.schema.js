const { z } = require('zod');

exports.createTaskSchema = z.object({
  body: z.object({
    subjectId: z.string().length(24).optional(),
    title: z.string().min(1),
    dueAt: z.string().datetime().optional(),
    priority: z.enum(['low', 'med', 'high']).optional(),
    estimatedMin: z.number().int().positive().optional()
  })
});

exports.updateTaskSchema = z.object({
  params: z.object({ id: z.string().length(24) }),
  body: z.object({
    subjectId: z.string().length(24).optional(),
    title: z.string().min(1).optional(),
    dueAt: z.string().datetime().optional(),
    priority: z.enum(['low', 'med', 'high']).optional(),
    estimatedMin: z.number().int().positive().optional(),
    status: z.enum(['todo', 'doing', 'done']).optional()
  })
});

exports.getTasksSchema = z.object({
  query: z.object({
    status: z.enum(['todo', 'doing', 'done']).optional(),
    subjectId: z.string().length(24).optional(),
    fromDue: z.string().datetime().optional(),
    toDue: z.string().datetime().optional()
  })
});
