const User = require('./user.model');
const AppError = require('../../utils/AppError');
const deletionRegistry = require('../../utils/deletionRegistry');

exports.getMe = async (userId) => {
  const user = await User.findById(userId);
  if (!user) throw new AppError('User not found', 404, 'NOT_FOUND');
  return user;
};

exports.updateMe = async (userId, data) => {
  const user = await User.findByIdAndUpdate(userId, data, { new: true, runValidators: true });
  if (!user) throw new AppError('User not found', 404, 'NOT_FOUND');
  return user;
};

exports.deleteMe = async (userId) => {
  // Delete associated data across all registered collections
  await deletionRegistry.deleteAllOwnedByUser(userId);
  // Finally delete the user
  await User.findByIdAndDelete(userId);
};
