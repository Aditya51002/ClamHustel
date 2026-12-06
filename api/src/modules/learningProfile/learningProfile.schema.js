const { z } = require('zod');

exports.updateProfileSchema = z.object({
  body: z.object({
    peakFocusPeriod: z.enum(['morning', 'afternoon', 'evening', 'night']).optional(),
    preferredSessionMin: z.number().int().positive().optional(),
    preferredBreakMin: z.number().int().positive().optional(),
    weeklyStudyHoursTarget: z.number().int().positive().optional(),
    hardestSubjectIds: z.array(z.string().length(24)).optional()
  })
});
