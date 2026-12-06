const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const refreshTokenSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  tokenHash: { type: String, required: true },
  expiresAt: { type: Date, required: true }
});

const RefreshToken = mongoose.model('RefreshToken', refreshTokenSchema);

// Register to be cleaned up on user delete
deletionRegistry.registerModel(RefreshToken);

module.exports = RefreshToken;
