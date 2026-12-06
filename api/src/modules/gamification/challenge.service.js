const UserChallenge = require('./userChallenge.model');
const config = require('./gamificationConfig');
const xpService = require('./xp.service');

const getPeriodStart = (windowType) => {
  const now = new Date();
  if (windowType === 'daily') {
    return now.toISOString().split('T')[0];
  } else {
    // Weekly: start of week (Sunday or Monday)
    const day = now.getDay();
    const diff = now.getDate() - day;
    const startOfWeek = new Date(now.setDate(diff));
    return startOfWeek.toISOString().split('T')[0];
  }
};

exports.checkChallenges = async (userId, eventType, eventData) => {
  for (const challengeDef of config.challenges) {
    if (challengeDef.eventType !== eventType) continue;

    const periodStart = getPeriodStart(challengeDef.window);
    let uc = await UserChallenge.findOne({ userId, challengeId: challengeDef.id, periodStart });

    if (!uc) {
      uc = await UserChallenge.create({ userId, challengeId: challengeDef.id, periodStart, progress: 0 });
    }

    if (!uc.completedAt) {
      uc.progress += 1;
      if (uc.progress >= challengeDef.target) {
        uc.completedAt = new Date();
        // Award XP via XP ledger
        await xpService.awardXp(userId, 'CHALLENGE_COMPLETED', `${challengeDef.id}_${periodStart}`, { eventType: 'DAILY_GOAL_MET', base: challengeDef.xpReward });
      }
      await uc.save();
    }
  }
};
