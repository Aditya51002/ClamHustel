const { z } = require('zod');
const fs = require('fs');
const path = require('path');

const schema = z.object({
  xpRules: z.record(z.any()),
  levelCurve: z.object({
    base: z.number().positive(),
    exponent: z.number().positive()
  }),
  streaks: z.array(z.object({
    key: z.string(),
    trigger: z.string(),
    requireStrict: z.boolean().optional()
  })),
  challenges: z.array(z.object({
    id: z.string(),
    title: z.string(),
    eventType: z.string(),
    target: z.number().positive(),
    window: z.enum(['daily', 'weekly']),
    xpReward: z.number().positive()
  }))
});

const filePath = path.join(__dirname, '../../data/gamification.json');
const rawData = JSON.parse(fs.readFileSync(filePath, 'utf-8'));

const parsed = schema.safeParse(rawData);
if (!parsed.success) {
  console.error('Invalid gamification.json configuration:', parsed.error.format());
  process.exit(1);
}

module.exports = parsed.data;
