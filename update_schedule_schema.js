const fs = require('fs');
const file = 'api/src/modules/schedules/schedule.schema.js';
let code = fs.readFileSync(file, 'utf8');

const updateSchemaStr = `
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
`;

code = code.replace(
  'exports.sessionIdParamSchema = z.object({',
  updateSchemaStr + '\nexports.sessionIdParamSchema = z.object({'
);

fs.writeFileSync(file, code);

const fileRoutes = 'api/src/modules/schedules/schedule.routes.js';
let codeRoutes = fs.readFileSync(fileRoutes, 'utf8');

codeRoutes = codeRoutes.replace(
  'const { createSessionSchema, generateScheduleSchema, acceptScheduleSchema, acceptPlanSchema, planIdParamSchema, updateDraftPlanSchema, sessionIdParamSchema, startSessionSchema, completeSessionSchema, rescheduleSessionSchema, extendSessionSchema, accountabilitySummarySchema } = require(\'./schedule.schema\');',
  'const { createSessionSchema, generateScheduleSchema, acceptScheduleSchema, acceptPlanSchema, planIdParamSchema, updateDraftPlanSchema, sessionIdParamSchema, updateSessionSchema, startSessionSchema, completeSessionSchema, rescheduleSessionSchema, extendSessionSchema, accountabilitySummarySchema } = require(\'./schedule.schema\');'
);

codeRoutes = codeRoutes.replace(
  '.patch(validate(sessionIdParamSchema), asyncHandler(controller.update))',
  '.patch(validate(updateSessionSchema), asyncHandler(controller.update))'
);

fs.writeFileSync(fileRoutes, codeRoutes);
