const { z } = require('zod');

exports.getHelplinesSchema = z.object({
  query: z.object({
    country: z.string().min(2).max(3).toUpperCase()
  })
});

exports.getNearbySchema = z.object({
  query: z.object({
    lat: z.string().transform(Number),
    lng: z.string().transform(Number),
    radiusM: z.string().regex(/^\d+$/).transform(Number).default('5000')
  })
});
