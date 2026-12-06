const LearningProfile = require('./learningProfile.model');
const lpData = require('../../data/learningProfileQuestions.json');

exports.getQuestions = () => lpData;

exports.getProfile = async (userId) => {
  let profile = await LearningProfile.findOne({ userId });
  if (!profile) {
    profile = await LearningProfile.create({ userId });
  }
  return profile;
};

exports.updateProfile = async (userId, data) => {
  return await LearningProfile.findOneAndUpdate(
    { userId },
    data,
    { new: true, upsert: true }
  );
};
