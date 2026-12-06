const { z } = require('zod');

exports.getInsightsSchema = z.object({
  query: z.object({
    days: z.string().regex(/^\d+$/).transform(Number).default('7')
  })
});
