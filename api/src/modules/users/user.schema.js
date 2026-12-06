const { z } = require('zod');

exports.updateMeSchema = z.object({
  body: z.object({
    name: z.string().min(1).optional(),
    timezone: z.string().min(1).optional()
  }).strict()
});
