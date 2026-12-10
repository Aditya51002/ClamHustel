const { z } = require('zod');

const isoDateRegex = /^\d{4}-\d{2}-\d{2}$/;
const objectIdSchema = z.string().regex(/^[0-9a-fA-F]{24}$/, 'Invalid ObjectId');

const availabilityWindowSchema = z.object({
  day: z.number().int().min(0).max(7),
  startMin: z.number().int().min(0).max(1439),
  endMin: z.number().int().min(1).max(1440)
}).refine((w) => w.endMin > w.startMin, {
  message: 'Availability endMin must be after startMin'
});

const draftSessionSchema = z.object({
  subjectId: objectIdSchema,
  taskId: objectIdSchema.nullable().optional(),
  title: z.string().trim().max(200).optional(),
  date: z.string().regex(isoDateRegex, 'Date must be YYYY-MM-DD'),
  startMin: z.number().int().min(0).max(1439),
  durationMin: z.number().int().positive().max(480),
  goal: z.string().trim().max(500).optional(),
  priority: z.enum(['low', 'med', 'high']).optional(),
  sessionType: z.enum(['FOCUS', 'SHORT_BREAK', 'LONG_BREAK']).optional()
});

exports.createSessionSchema = z.object({
  body: z.object({
    subjectId: objectIdSchema,
    taskId: objectIdSchema.nullable().optional(),
    title: z.string().trim().max(200).optional(),
    date: z.string().regex(isoDateRegex),
    startMin: z.number().int().min(0).max(1439),
    durationMin: z.number().int().positive().max(480),
    goal: z.string().optional(),
    priority: z.enum(['low', 'med', 'high']).optional(),
    done: z.boolean().optional()
  })
});

exports.generateScheduleSchema = z.object({
  body: z.object({
    startDate: z.string().regex(isoDateRegex).optional(),
    horizonDays: z.number().int().min(1).max(60).default(7),
    targetExamDate: z.string().regex(isoDateRegex).nullable().optional(),
    subjectIds: z.array(objectIdSchema).optional(),
    subjectExamDates: z.record(z.string().regex(isoDateRegex)).optional(),
    subjectPriorities: z.record(z.number().int().min(1).max(5)).optional(),
    taskIds: z.array(objectIdSchema).optional(),
    availability: z.array(availabilityWindowSchema).min(1),
    maxDailyMinutes: z.number().int().min(15).max(960).nullable().optional(),
    preferredStudyPeriod: z.enum(['morning', 'afternoon', 'evening', 'night', 'flexible']).optional(),
    breakMinutes: z.number().int().min(0).max(60).optional(),
    preferredSessionMinutes: z.number().int().min(15).max(240).optional(),
    requirements: z.string().trim().max(2000).optional(),
    includeExistingTasks: z.boolean().optional().default(true),
    taskSelectionMode: z.enum(['ALL', 'SELECTED', 'NONE']).optional(),
    useLearningProfile: z.boolean().optional().default(true),
    includeMoodContext: z.boolean().optional().default(false),
    parentPlanId: objectIdSchema.nullable().optional()
  })
});

exports.updateDraftPlanSchema = z.object({
  params: z.object({
    planId: objectIdSchema
  }),
  body: z.object({
    title: z.string().trim().min(1).max(200).optional(),
    summary: z.string().trim().max(2000).optional(),
    proposedSessions: z.array(draftSessionSchema).min(1)
  })
});

exports.planIdParamSchema = z.object({
  params: z.object({
    planId: objectIdSchema
  })
});

exports.acceptPlanSchema = z.object({
  params: z.object({
    planId: objectIdSchema
  }),
  body: z.object({
    sessions: z.array(draftSessionSchema).optional()
  }).optional()
});

exports.acceptScheduleSchema = z.object({
  body: z.object({
    sessions: z.array(draftSessionSchema).min(1)
  })
});


exports.updateSessionSchema = z.object({
  params: z.object({
    id: objectIdSchema
  }),
  body: z.object({
    subjectId: objectIdSchema.optional(),
    taskId: objectIdSchema.nullable().optional(),
    title: z.string().trim().max(200).optional(),
    date: z.string().regex(isoDateRegex, 'Date must be YYYY-MM-DD').optional(),
    startMin: z.number().int().min(0).max(1439).optional(),
    durationMin: z.number().int().positive().max(480).optional(),
    goal: z.string().trim().max(500).optional(),
    priority: z.enum(['low', 'med', 'high']).optional(),
    done: z.boolean().optional()
  }).strict() // Use strict to reject unexpected fields like userId, xp, etc.
});

exports.sessionIdParamSchema = z.object({
  params: z.object({
    id: objectIdSchema
  })
});

exports.startSessionSchema = z.object({
  params: z.object({
    id: objectIdSchema
  }),
  body: z.object({
    focusSessionId: objectIdSchema.nullable().optional()
  }).optional()
});

exports.completeSessionSchema = z.object({
  params: z.object({
    id: objectIdSchema
  }),
  body: z.object({
    focusSessionId: objectIdSchema.nullable().optional()
  }).optional()
});

exports.rescheduleSessionSchema = z.object({
  params: z.object({
    id: objectIdSchema
  }),
  body: z.object({
    date: z.string().regex(isoDateRegex, 'Date must be YYYY-MM-DD'),
    startMin: z.number().int().min(0).max(1439),
    durationMin: z.number().int().positive().max(480).optional()
  })
});

exports.extendSessionSchema = z.object({
  params: z.object({
    id: objectIdSchema
  }),
  body: z.object({
    extensionMin: z.number().int().min(1).max(120),
    autoAdjustUpcoming: z.boolean().optional(),
    clientEventId: z.string().trim().min(1).max(120).optional()
  })
});

exports.accountabilitySummarySchema = z.object({
  query: z.object({
    date: z.string().regex(isoDateRegex, 'Date must be YYYY-MM-DD').optional()
  }).optional()
});
