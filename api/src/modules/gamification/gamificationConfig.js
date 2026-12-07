const { z } = require('zod');
const fs = require('fs');
const path = require('path');

const challengeSchema = z.object({
  id: z.string(),
  title: z.string(),
  description: z.string().optional(),
  eventType: z.string(),
  eventTypes: z.array(z.string()).optional(),
  target: z.number().positive(),
  window: z.enum(['daily', 'weekly', 'special']),
  xpReward: z.number().positive(),
  category: z.enum(['academic', 'wellbeing', 'general']).default('general'),
  optional: z.boolean().optional()
});

const achievementSchema = z.object({
  id: z.string(),
  title: z.string(),
  description: z.string(),
  badgeName: z.string(),
  category: z.enum(['academic', 'wellbeing', 'general']),
  tier: z.enum(['bronze', 'silver', 'gold', 'legendary']),
  metric: z.string(),
  target: z.number().positive()
});

const featureUnlockSchema = z.object({
  id: z.string(),
  level: z.number().int().positive(),
  title: z.string(),
  description: z.string()
});

const schema = z.object({
  xpRules: z.record(z.any()),
  levelCurve: z.object({
    base: z.number().positive(),
    exponent: z.number().positive()
  }),
  streaks: z.array(z.object({
    key: z.string(),
    trigger: z.string(),
    triggers: z.array(z.string()).optional(),
    requireStrict: z.boolean().optional(),
    category: z.enum(['academic', 'wellbeing', 'general']).optional()
  })),
  challenges: z.array(challengeSchema),
  achievements: z.array(achievementSchema).default([]),
  featureUnlocks: z.array(featureUnlockSchema).default([])
});

const filePath = path.join(__dirname, '../../data/gamification.json');
const rawData = JSON.parse(fs.readFileSync(filePath, 'utf-8'));

const parsed = schema.safeParse(rawData);
if (!parsed.success) {
  console.error('Invalid gamification.json configuration:', parsed.error.format());
  process.exit(1);
}

module.exports = parsed.data;
