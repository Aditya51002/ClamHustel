const Subject = require('./subject.model');

exports.create = async (userId, data) => Subject.create({ ...data, userId });
exports.getAll = async (userId) => Subject.find({ userId }).sort({ createdAt: -1 });
exports.update = async (id, userId, data) => Subject.findOneAndUpdate({ _id: id, userId }, data, { new: true });
exports.remove = async (id, userId) => Subject.findOneAndDelete({ _id: id, userId });
