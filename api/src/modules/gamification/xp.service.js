const XpLedger = require('./xp.model');
const config = require('./gamificationConfig');

exports.computeXp = (event, rules) => {
  const rule = rules[event.eventType];
  if (!rule) return 0;

  switch (event.eventType) {
    case 'TASK_COMPLETED':
      const mult = rule.priorityMultiplier[event.priority] || 1;
      return Math.round(rule.base * mult);
    case 'POMODORO_COMPLETED':
    case 'FOCUS_COMPLETED':
      return Math.round(event.focusMin * rule.perMinute * (event.strict ? (rule.strictMultiplier || 1) : 1));
    case 'QUIZ_SUBMITTED':
      let xp = event.correctCount * rule.perCorrect;
      if (event.score === 100) xp += rule.perfectBonus;
      return xp;
    case 'FOCUS_BROKEN':
      return -rule.penalty;
    case 'DAILY_GOAL_MET':
      return rule.base;
    case 'MOOD_LOGGED':
      return rule.base;
    default:
      return 0;
  }
};

exports.levelFromXp = (total, curve) => {
  let level = 1;
  let xpRequiredForNext = Math.round(curve.base * Math.pow(level, curve.exponent));
  
  while (total >= xpRequiredForNext) {
    total -= xpRequiredForNext;
    level++;
    xpRequiredForNext = Math.round(curve.base * Math.pow(level, curve.exponent));
  }

  return {
    level,
    xpIntoLevel: total,
    xpForNext: xpRequiredForNext
  };
};

exports.awardXp = async (userId, eventType, sourceId, eventData) => {
  const amount = exports.computeXp({ eventType, ...eventData }, config.xpRules);
  if (amount === 0) return;

  // Check daily caps if applicable
  const rule = config.xpRules[eventType];
  if (rule && rule.dailyCap) {
    const todayStr = new Date().toISOString().split('T')[0];
    const startOfDay = new Date(todayStr);
    
    const todayEntries = await XpLedger.find({
      userId,
      eventType,
      createdAt: { $gte: startOfDay }
    });
    
    const todayTotal = todayEntries.reduce((acc, e) => acc + e.amount, 0);
    if (todayTotal >= rule.dailyCap) return;
  }

  try {
    await XpLedger.create({ userId, eventType, sourceId, amount });
  } catch (err) {
    // Unique index violation (duplicate sourceId) is safely ignored
    if (err.code !== 11000) throw err;
  }
};
