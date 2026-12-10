const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const userAchievementSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  achievementId: { type: String, required: true },
  progress: { type: Number, default: 0 },
  unlockedAt: { type: Date, default: null }
});

userAchievementSchema.index({ userId: 1, achievementId: 1 }, { unique: true });

const UserAchievement = mongoose.model('UserAchievement', userAchievementSchema);
deletionRegistry.registerModel(UserAchievement);
module.exports = UserAchievement;
