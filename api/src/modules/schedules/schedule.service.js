const StudySession = require('./studySession.model');
const Subject = require('../subjects/subject.model');
const Task = require('../tasks/task.model');
const LearningProfile = require('../learningProfile/learningProfile.model');
const aiClient = require('../ai/aiClient');
const AppError = require('../../utils/AppError');

const checkOverlap = async (userId, date, startMin, durationMin, excludeId = null) => {
  const endMin = startMin + durationMin;
  const sessions = await StudySession.find({ userId, date, ...(excludeId ? { _id: { $ne: excludeId } } : {}) });
  
  for (const s of sessions) {
    const sEnd = s.startMin + s.durationMin;
    // Check overlap: (StartA < EndB) and (EndA > StartB)
    if (startMin < sEnd && endMin > s.startMin) {
      return true;
    }
  }
  return false;
};

exports.create = async (userId, data) => {
  if (await checkOverlap(userId, data.date, data.startMin, data.durationMin)) {
    throw new AppError('Study session overlaps with an existing session', 400, 'OVERLAP_ERROR');
  }
  return StudySession.create({ ...data, userId, source: 'manual' });
};

exports.getByDateRange = async (userId, fromDate, toDate) => {
  return StudySession.find({ userId, date: { $gte: fromDate, $lte: toDate } }).sort({ date: 1, startMin: 1 });
};

exports.update = async (id, userId, data) => {
  const session = await StudySession.findOne({ _id: id, userId });
  if (!session) return null;

  const date = data.date || session.date;
  const startMin = data.startMin !== undefined ? data.startMin : session.startMin;
  const durationMin = data.durationMin !== undefined ? data.durationMin : session.durationMin;

  if (await checkOverlap(userId, date, startMin, durationMin, id)) {
    throw new AppError('Study session overlaps with an existing session', 400, 'OVERLAP_ERROR');
  }

  return StudySession.findOneAndUpdate({ _id: id, userId }, data, { new: true });
};

exports.remove = async (id, userId) => StudySession.findOneAndDelete({ _id: id, userId });

exports.generateAiPreview = async (userId, horizonDays, availability) => {
  const subjects = await Subject.find({ userId }).lean();
  const tasks = await Task.find({ userId, status: { $ne: 'done' } }).lean();
  const profile = await LearningProfile.findOne({ userId }).lean();

  const payload = {
    subjects: subjects.map(s => ({ id: s._id.toString(), name: s.name, difficulty: s.difficulty, examDate: s.examDate })),
    tasks: tasks.map(t => ({ id: t._id.toString(), name: t.title, subjectId: t.subjectId?.toString() })),
    availability,
    learningProfile: profile ? profile.peakFocusPeriod : 'morning',
    horizonDays,
    startDate: new Date().toISOString().slice(0, 10)
  };

  const aiRes = await aiClient.generatePlanner(payload);
  return aiRes.sessions; // Returns preview
};

exports.acceptSessions = async (userId, sessions) => {
  const created = [];
  for (const s of sessions) {
    if (!(await checkOverlap(userId, s.date, s.startMin, s.durationMin))) {
      const doc = await StudySession.create({ ...s, userId, source: 'ai', done: false });
      created.push(doc);
    }
  }
  return created;
};
