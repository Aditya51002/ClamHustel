const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const gamificationProfileSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true, unique: true },
  totalXp: { type: Number, default: 0, min: 0 },
  academicXp: { type: Number, default: 0, min: 0 },
  wellbeingXp: { type: Number, default: 0, min: 0 },
  level: { type: Number, default: 1, min: 1 },
  activityCounts: { type: mongoose.Schema.Types.Mixed, default: {} },
  unlockedFeatureIds: { type: [String], default: [] },
  updatedAt: { type: Date, default: Date.now }
});

const GamificationProfile = mongoose.model('GamificationProfile', gamificationProfileSchema);
deletionRegistry.registerModel(GamificationProfile);
module.exports = GamificationProfile;
