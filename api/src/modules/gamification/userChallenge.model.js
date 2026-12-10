const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const userChallengeSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  challengeId: { type: String, required: true },
  periodStart: { type: String, required: true }, // yyyy-mm-dd (start of week or day)
  progress: { type: Number, default: 0 },
  completedAt: { type: Date }
});

userChallengeSchema.index({ userId: 1, challengeId: 1, periodStart: 1 }, { unique: true });

const UserChallenge = mongoose.model('UserChallenge', userChallengeSchema);
deletionRegistry.registerModel(UserChallenge);
module.exports = UserChallenge;
