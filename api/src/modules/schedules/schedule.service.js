const crypto = require('crypto');
const mongoose = require('mongoose');
const StudySession = require('./studySession.model');
const StudyPlan = require('./studyPlan.model');
const Subject = require('../subjects/subject.model');
const Task = require('../tasks/task.model');
const LearningProfile = require('../learningProfile/learningProfile.model');
const aiClient = require('../ai/aiClient');
const studyPlanContextService = require('./studyPlanContext.service');
const AppError = require('../../utils/AppError');

const toIsoDate = (date) => date.toISOString().slice(0, 10);

const normalizeWeekday = (day) => (day === 7 ? 0 : ((day % 7) + 7) % 7);

const dateToWeekday = (isoDate) => new Date(`${isoDate}T00:00:00Z`).getUTCDay();

const addDaysIso = (isoDate, deltaDays) => {
  const dt = new Date(`${isoDate}T00:00:00Z`);
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return toIsoDate(dt);
};

const slotsOverlap = (startA, durA, startB, durB) => {
  const endA = startA + durA;
  const endB = startB + durB;
  return startA < endB && endA > startB;
};

const checkOverlap = async (userId, date, startMin, durationMin, excludeId = null) => {
  const sessions = await StudySession.find({
    userId,
    date,
    ...(excludeId ? { _id: { $ne: excludeId } } : {})
  }).lean();

  return sessions.some((s) => slotsOverlap(startMin, durationMin, s.startMin, s.durationMin));
};

/**
 * Validates candidate sessions strictly against ownership, time bounds, availability windows,
 * exam dates, daily limits, internal overlaps, and already persisted schedule slots.
 */
function validateCandidateSessions({
  sessions,
  subjectMap,
  taskMap,
  existingSessionsByDate,
  availability = [],
  maxDailyMinutes = null,
  startDate = null,
  horizonDays = null,
  targetExamDate = null,
  subjectExamDates = {},
  rejectPastDates = false
}) {
  const todayIso = toIsoDate(new Date());
  const horizonEndIso = startDate && horizonDays
    ? addDaysIso(startDate, Math.max(horizonDays - 1, 0))
    : null;

  const availabilityByDay = new Map();
  availability.forEach((slot) => {
    const dayKey = normalizeWeekday(slot.day);
    if (!availabilityByDay.has(dayKey)) availabilityByDay.set(dayKey, []);
    availabilityByDay.get(dayKey).push(slot);
  });

  const validSessions = [];
  const conflicts = [];
  const warnings = [];
  const acceptedByDate = new Map();
  const dailyTotals = new Map();
  const seenKeys = new Set();

  sessions.forEach((raw, index) => {
    const subjectId = raw.subjectId ? String(raw.subjectId) : '';
    const subject = subjectMap.get(subjectId);
    if (!subject) {
      conflicts.push({ index, reason: `Unknown or unauthorized subject '${subjectId}'.` });
      return;
    }

    const taskId = raw.taskId ? String(raw.taskId) : null;
    if (taskId) {
      const task = taskMap.get(taskId);
      if (!task) {
        conflicts.push({ index, reason: `Unknown or unauthorized task '${taskId}'.` });
        return;
      }
      if (task.subjectId && String(task.subjectId) !== subjectId) {
        conflicts.push({ index, reason: `Task '${task.title}' does not belong to selected subject '${subject.name}'.` });
        return;
      }
    }

    const date = typeof raw.date === 'string' ? raw.date.slice(0, 10) : '';
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || Number.isNaN(Date.parse(`${date}T00:00:00Z`))) {
      conflicts.push({ index, reason: `Invalid session date '${raw.date}'.` });
      return;
    }

    if (rejectPastDates && date < todayIso) {
      conflicts.push({ index, date, reason: `Session on ${date} cannot be scheduled in the past.` });
      return;
    }

    if (startDate && date < startDate) {
      conflicts.push({ index, date, reason: `Session on ${date} is before planning start date ${startDate}.` });
      return;
    }

    if (horizonEndIso && date > horizonEndIso) {
      conflicts.push({ index, date, reason: `Session on ${date} exceeds planning horizon ending ${horizonEndIso}.` });
      return;
    }

    const overrideExam = subjectExamDates?.[subjectId] || null;
    const subjectExamIso = overrideExam || (subject.examDate ? toIsoDate(new Date(subject.examDate)) : null);
    const effectiveCutoff = [subjectExamIso, targetExamDate].filter(Boolean).sort()[0] || null;
    if (effectiveCutoff && date > effectiveCutoff) {
      conflicts.push({
        index,
        date,
        reason: `Session for ${subject.name} on ${date} is after exam date ${effectiveCutoff}.`
      });
      return;
    }

    const startMin = Number(raw.startMin);
    const durationMin = Number(raw.durationMin);
    if (!Number.isInteger(startMin) || !Number.isInteger(durationMin) || durationMin <= 0 || durationMin > 480) {
      conflicts.push({ index, date, reason: `Session on ${date} has invalid duration (${raw.durationMin} min).` });
      return;
    }
    if (startMin < 0 || startMin >= 1440 || startMin + durationMin > 1440) {
      conflicts.push({ index, date, reason: `Session on ${date} extends outside 00:00–24:00.` });
      return;
    }

    if (availabilityByDay.size > 0) {
      const dayWindows = availabilityByDay.get(dateToWeekday(date)) || [];
      if (dayWindows.length === 0) {
        conflicts.push({ index, date, reason: `Session on ${date} falls on an unavailable weekday.` });
        return;
      }
      const fitsWindow = dayWindows.some(
        (w) => w.startMin <= startMin && startMin + durationMin <= w.endMin
      );
      if (!fitsWindow) {
        conflicts.push({ index, date, reason: `Session on ${date} falls outside configured availability hours.` });
        return;
      }
    }

    const dedupKey = `${subjectId}|${taskId || ''}|${date}|${startMin}|${durationMin}`;
    if (seenKeys.has(dedupKey)) {
      conflicts.push({ index, date, reason: `Duplicate session on ${date} at ${startMin}.` });
      return;
    }

    const persistedOnDate = existingSessionsByDate.get(date) || [];
    if (persistedOnDate.some((s) => slotsOverlap(startMin, durationMin, s.startMin, s.durationMin))) {
      conflicts.push({ index, date, reason: `Session on ${date} overlaps an existing scheduled session.` });
      return;
    }

    const draftOnDate = acceptedByDate.get(date) || [];
    if (draftOnDate.some((s) => slotsOverlap(startMin, durationMin, s.startMin, s.durationMin))) {
      conflicts.push({ index, date, reason: `Session on ${date} overlaps another session in this plan.` });
      return;
    }

    if (maxDailyMinutes !== null && maxDailyMinutes !== undefined) {
      const nextDayTotal = (dailyTotals.get(date) || 0) + durationMin;
      if (nextDayTotal > maxDailyMinutes) {
        conflicts.push({
          index,
          date,
          reason: `Sessions on ${date} exceed daily limit of ${maxDailyMinutes} min.`
        });
        return;
      }
      dailyTotals.set(date, nextDayTotal);
    }

    const priority = ['low', 'med', 'high'].includes((raw.priority || '').toLowerCase())
      ? raw.priority.toLowerCase()
      : 'med';
    const sessionType = ['FOCUS', 'SHORT_BREAK', 'LONG_BREAK'].includes((raw.sessionType || '').toUpperCase())
      ? raw.sessionType.toUpperCase()
      : 'FOCUS';

    const cleaned = {
      subjectId,
      ...(taskId ? { taskId } : {}),
      title: (raw.title || '').trim() || `${subject.name}: ${(raw.goal || 'Study session').trim().slice(0, 60)}`,
      date,
      startMin,
      durationMin,
      goal: (raw.goal || '').trim() || `Study ${subject.name}`,
      priority,
      sessionType
    };

    seenKeys.add(dedupKey);
    if (!acceptedByDate.has(date)) acceptedByDate.set(date, []);
    acceptedByDate.get(date).push(cleaned);
    validSessions.push(cleaned);
  });

  conflicts.forEach((c) => {
    if (!warnings.includes(c.reason)) warnings.push(c.reason);
  });

  return { validSessions, conflicts, warnings };
}

exports.create = async (userId, data) => {
  const subject = await Subject.findOne({ _id: data.subjectId, userId }).lean();
  if (!subject) throw new AppError('Subject not found', 404, 'NOT_FOUND');

  if (data.taskId) {
    const task = await Task.findOne({ _id: data.taskId, userId }).lean();
    if (!task) throw new AppError('Task not found', 404, 'NOT_FOUND');
  }

  if (await checkOverlap(userId, data.date, data.startMin, data.durationMin)) {
    throw new AppError('Study session overlaps with an existing session', 400, 'OVERLAP_ERROR');
  }
  return StudySession.create({ ...data, userId, source: 'manual' });
};

exports.getByDateRange = async (userId, fromDate, toDate) => {
  const filter = { userId };
  if (fromDate || toDate) {
    filter.date = {};
    if (fromDate) filter.date.$gte = fromDate;
    if (toDate) filter.date.$lte = toDate;
  }
  return StudySession.find(filter).sort({ date: 1, startMin: 1 });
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

/**
 * Generates an AI study plan proposal and stores it as a DRAFT StudyPlan without modifying the active schedule.
 */
exports.generateAiPreview = async (userId, options) => {
  const {
    startDate = toIsoDate(new Date()),
    horizonDays = 7,
    targetExamDate = null,
    subjectIds = null,
    subjectExamDates = {},
    subjectPriorities = {},
    taskIds = null,
    availability = [],
    maxDailyMinutes = null,
    preferredStudyPeriod = 'flexible',
    breakMinutes = 10,
    preferredSessionMinutes = 50,
    requirements = '',
    includeExistingTasks = true,
    useLearningProfile = true,
    includeMoodContext = false,
    parentPlanId = null
  } = options;

  const todayIso = toIsoDate(new Date());
  if (startDate < todayIso) {
    throw new AppError('Planning start date cannot be in the past', 400, 'INVALID_START_DATE');
  }
  if (targetExamDate && targetExamDate < startDate) {
    throw new AppError('Target exam date cannot be before planning start date', 400, 'INVALID_EXAM_DATE');
  }

  const allUserSubjects = await Subject.find({ userId }).lean();
  const userSubjectMap = new Map(allUserSubjects.map((s) => [s._id.toString(), s]));

  let selectedSubjects = allUserSubjects;
  if (Array.isArray(subjectIds) && subjectIds.length > 0) {
    const missing = subjectIds.filter((id) => !userSubjectMap.has(String(id)));
    if (missing.length > 0) {
      throw new AppError('One or more selected subjects were not found for this user', 400, 'INVALID_SUBJECT_ID', { missing });
    }
    selectedSubjects = subjectIds.map((id) => userSubjectMap.get(String(id)));
  }

  if (selectedSubjects.length === 0) {
    throw new AppError('Add or select at least one subject before generating a study plan', 400, 'NO_SUBJECTS');
  }

  const openUserTasks = await Task.find({ userId, status: { $ne: 'done' } }).lean();
  const userTaskMap = new Map(openUserTasks.map((t) => [t._id.toString(), t]));

  let selectedTasks = [];
  if (includeExistingTasks) {
    if (Array.isArray(taskIds) && taskIds.length > 0) {
      const missingTasks = taskIds.filter((id) => !userTaskMap.has(String(id)));
      if (missingTasks.length > 0) {
        throw new AppError('One or more selected tasks were not found for this user', 400, 'INVALID_TASK_ID', { missingTasks });
      }
      selectedTasks = taskIds.map((id) => userTaskMap.get(String(id)));
    } else {
      const selectedSubjectSet = new Set(selectedSubjects.map((s) => s._id.toString()));
      selectedTasks = openUserTasks.filter((t) => !t.subjectId || selectedSubjectSet.has(t.subjectId.toString()));
    }
  }

  let version = 1;
  let resolvedParentId = null;
  if (parentPlanId) {
    const parentPlan = await StudyPlan.findOne({ _id: parentPlanId, userId }).lean();
    if (!parentPlan) {
      throw new AppError('Parent study plan not found', 404, 'NOT_FOUND');
    }
    version = (parentPlan.version || 1) + 1;
    resolvedParentId = parentPlan._id;
  }

  const endDate = addDaysIso(startDate, Math.max(horizonDays - 1, 0));
  const [profile, existingSessions, plannerContext] = await Promise.all([
    useLearningProfile ? LearningProfile.findOne({ userId }).lean() : Promise.resolve(null),
    StudySession.find({ userId, date: { $gte: startDate, $lte: endDate } }).lean(),
    studyPlanContextService.buildStudyPlanContext(userId, { useLearningProfile, includeMoodContext })
  ]);

  const effectiveSessionMinutes = preferredSessionMinutes || profile?.preferredSessionMin || 50;
  const effectiveBreakMinutes = breakMinutes ?? profile?.preferredBreakMin ?? 10;
  const effectiveStudyPeriod = preferredStudyPeriod !== 'flexible'
    ? preferredStudyPeriod
    : (profile?.peakFocusPeriod || 'flexible');

  const learningProfileText = profile && useLearningProfile
    ? `Peak focus: ${profile.peakFocusPeriod || 'unspecified'}, preferred session: ${profile.preferredSessionMin || 50}m, break: ${profile.preferredBreakMin || 10}m, weekly target: ${profile.weeklyStudyHoursTarget || 'unspecified'}h`
    : 'None';

  const payload = {
    subjects: selectedSubjects.map((s) => {
      const id = s._id.toString();
      const examIso = subjectExamDates[id] || (s.examDate ? toIsoDate(new Date(s.examDate)) : null);
      return {
        id,
        name: s.name,
        difficulty: s.difficulty,
        ...(examIso ? { examDate: examIso } : {}),
        ...(subjectPriorities[id] ? { priority: subjectPriorities[id] } : {})
      };
    }),
    tasks: selectedTasks.map((t) => ({
      id: t._id.toString(),
      name: t.title,
      ...(t.subjectId ? { subjectId: t.subjectId.toString() } : {}),
      priority: t.priority,
      estimatedMin: t.estimatedMin,
      ...(t.dueAt ? { dueAt: toIsoDate(new Date(t.dueAt)) } : {})
    })),
    availability,
    learningProfile: learningProfileText,
    horizonDays,
    startDate,
    ...(targetExamDate ? { targetExamDate } : {}),
    ...(maxDailyMinutes ? { maxDailyMinutes } : {}),
    preferredStudyPeriod: effectiveStudyPeriod,
    breakMinutes: effectiveBreakMinutes,
    preferredSessionMinutes: effectiveSessionMinutes,
    requirements: requirements || 'Balanced study and exam revision',
    plannerContext,
    existingScheduledSlots: existingSessions.map((s) => ({
      date: s.date,
      startMin: s.startMin,
      durationMin: s.durationMin
    }))
  };

  const aiRes = await aiClient.generatePlanner(payload);
  const rawSessions = Array.isArray(aiRes?.sessions) ? aiRes.sessions : [];

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const selectedSubjectMap = new Map(selectedSubjects.map((s) => [s._id.toString(), s]));
  const selectedTaskMap = new Map(selectedTasks.map((t) => [t._id.toString(), t]));

  const validation = validateCandidateSessions({
    sessions: rawSessions,
    subjectMap: selectedSubjectMap,
    taskMap: selectedTaskMap,
    existingSessionsByDate: existingByDate,
    availability,
    maxDailyMinutes,
    startDate,
    horizonDays,
    targetExamDate,
    subjectExamDates,
    rejectPastDates: true
  });

  const combinedWarnings = [...new Set([...(aiRes?.warnings || []), ...validation.warnings])];
  if (validation.validSessions.length === 0) {
    throw new AppError(
      combinedWarnings[0] || 'AI could not generate any valid non-conflicting sessions for your availability and constraints.',
      422,
      'PLAN_VALIDATION_FAILED',
      { warnings: combinedWarnings, conflicts: validation.conflicts }
    );
  }

  const subjectSummaryNames = selectedSubjects.slice(0, 3).map((s) => s.name).join(', ');
  const draft = await StudyPlan.create({
    userId,
    title: (aiRes?.title || '').trim() || `Study Plan: ${subjectSummaryNames}`,
    summary: (aiRes?.summary || '').trim() || `${validation.validSessions.length} sessions scheduled (${startDate} – ${endDate}).`,
    status: 'DRAFT',
    generationId: crypto.randomUUID(),
    parentPlanId: resolvedParentId,
    version,
    inputConfig: {
      startDate,
      horizonDays,
      targetExamDate,
      subjectIds: selectedSubjects.map((s) => s._id),
      subjectExamDates,
      subjectPriorities,
      taskIds: selectedTasks.map((t) => t._id),
      availability,
      maxDailyMinutes,
      preferredStudyPeriod: effectiveStudyPeriod,
      breakMinutes: effectiveBreakMinutes,
      preferredSessionMinutes: effectiveSessionMinutes,
      requirements,
      includeExistingTasks,
      useLearningProfile,
      includeMoodContext
    },
    proposedSessions: validation.validSessions,
    warnings: combinedWarnings
  });

  return {
    plan: draft.toObject(),
    preview: draft.proposedSessions.map((s) => ({
      subjectId: String(s.subjectId),
      ...(s.taskId ? { taskId: String(s.taskId) } : {}),
      title: s.title,
      date: s.date,
      startMin: s.startMin,
      durationMin: s.durationMin,
      goal: s.goal,
      priority: s.priority,
      sessionType: s.sessionType
    }))
  };
};

exports.listPlans = async (userId) => {
  return StudyPlan.find({ userId }).sort({ createdAt: -1 }).limit(30).lean();
};

exports.getPlanById = async (planId, userId) => {
  const plan = await StudyPlan.findOne({ _id: planId, userId }).lean();
  if (!plan) throw new AppError('Study plan not found', 404, 'NOT_FOUND');
  return plan;
};

exports.updateDraftPlan = async (planId, userId, { title, summary, proposedSessions }) => {
  const plan = await StudyPlan.findOne({ _id: planId, userId });
  if (!plan) throw new AppError('Study plan not found', 404, 'NOT_FOUND');
  if (plan.status !== 'DRAFT') {
    throw new AppError(`Cannot edit a study plan with status ${plan.status}`, 409, 'INVALID_PLAN_TRANSITION');
  }

  const subjects = await Subject.find({ userId }).lean();
  const tasks = await Task.find({ userId }).lean();
  const dates = [...new Set(proposedSessions.map((s) => s.date))];
  const existingSessions = await StudySession.find({ userId, date: { $in: dates } }).lean();

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const validation = validateCandidateSessions({
    sessions: proposedSessions,
    subjectMap: new Map(subjects.map((s) => [s._id.toString(), s])),
    taskMap: new Map(tasks.map((t) => [t._id.toString(), t])),
    existingSessionsByDate: existingByDate,
    availability: plan.inputConfig?.availability || [],
    maxDailyMinutes: plan.inputConfig?.maxDailyMinutes ?? null,
    targetExamDate: plan.inputConfig?.targetExamDate || null,
    subjectExamDates: plan.inputConfig?.subjectExamDates || {},
    rejectPastDates: true
  });

  if (validation.conflicts.length > 0) {
    throw new AppError(
      validation.conflicts[0].reason,
      400,
      'PLAN_VALIDATION_ERROR',
      { conflicts: validation.conflicts }
    );
  }

  if (title) plan.title = title;
  if (summary !== undefined) plan.summary = summary;
  plan.proposedSessions = validation.validSessions;
  plan.warnings = validation.warnings;
  await plan.save();

  return plan.toObject();
};

const supportsTransactions = () => {
  try {
    const topologyType = mongoose.connection?.client?.topology?.description?.type;
    return topologyType === 'ReplicaSetWithPrimary' || topologyType === 'Sharded';
  } catch {
    return false;
  }
};

exports.acceptDraftPlan = async (planId, userId, overrideSessions = null) => {
  const plan = await StudyPlan.findOne({ _id: planId, userId });
  if (!plan) throw new AppError('Study plan not found', 404, 'NOT_FOUND');

  if (plan.status === 'ACCEPTED' || plan.status === 'ACTIVE') {
    throw new AppError('Study plan has already been accepted', 409, 'DUPLICATE_ACCEPTANCE');
  }
  if (plan.status !== 'DRAFT') {
    throw new AppError(`Cannot accept a study plan with status ${plan.status}`, 409, 'INVALID_PLAN_TRANSITION');
  }

  const candidateSessions = overrideSessions && overrideSessions.length > 0
    ? overrideSessions
    : (plan.proposedSessions || []);

  if (!candidateSessions.length) {
    throw new AppError('Cannot accept a plan with no sessions', 400, 'EMPTY_PLAN');
  }

  const [subjects, tasks, existingSessions] = await Promise.all([
    Subject.find({ userId }).lean(),
    Task.find({ userId }).lean(),
    StudySession.find({
      userId,
      date: { $in: [...new Set(candidateSessions.map((s) => s.date))] }
    }).lean()
  ]);

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const validation = validateCandidateSessions({
    sessions: candidateSessions,
    subjectMap: new Map(subjects.map((s) => [s._id.toString(), s])),
    taskMap: new Map(tasks.map((t) => [t._id.toString(), t])),
    existingSessionsByDate: existingByDate,
    availability: plan.inputConfig?.availability || [],
    maxDailyMinutes: plan.inputConfig?.maxDailyMinutes ?? null,
    targetExamDate: plan.inputConfig?.targetExamDate || null,
    subjectExamDates: plan.inputConfig?.subjectExamDates || {},
    rejectPastDates: true
  });

  if (validation.conflicts.length > 0) {
    throw new AppError(
      `Cannot accept plan: ${validation.conflicts[0].reason}`,
      409,
      'SCHEDULE_CONFLICT',
      { conflicts: validation.conflicts }
    );
  }

  const now = new Date();
  const docsToInsert = validation.validSessions.map((s) => ({
    userId,
    subjectId: s.subjectId,
    ...(s.taskId ? { taskId: s.taskId } : {}),
    planId: plan._id,
    title: s.title,
    date: s.date,
    startMin: s.startMin,
    durationMin: s.durationMin,
    goal: s.goal,
    priority: s.priority || 'med',
    source: 'ai',
    done: false
  }));

  if (supportsTransactions()) {
    const dbSession = await mongoose.startSession();
    try {
      let result;
      await dbSession.withTransaction(async () => {
        const claimed = await StudyPlan.findOneAndUpdate(
          { _id: planId, userId, status: 'DRAFT' },
          { $set: { status: 'ACCEPTED', acceptedAt: now, proposedSessions: validation.validSessions } },
          { new: true, session: dbSession }
        );
        if (!claimed) {
          throw new AppError('Study plan has already been processed', 409, 'DUPLICATE_ACCEPTANCE');
        }
        const inserted = await StudySession.insertMany(docsToInsert, { session: dbSession });
        result = { plan: claimed.toObject(), sessions: inserted };
      });
      return result;
    } finally {
      await dbSession.endSession();
    }
  }

  // Standalone Mongo fallback with conditional compare-and-set + rollback on error
  const claimed = await StudyPlan.findOneAndUpdate(
    { _id: planId, userId, status: 'DRAFT' },
    { $set: { status: 'ACCEPTED', acceptedAt: now, proposedSessions: validation.validSessions } },
    { new: true }
  );
  if (!claimed) {
    throw new AppError('Study plan has already been accepted or modified', 409, 'DUPLICATE_ACCEPTANCE');
  }

  try {
    const inserted = await StudySession.insertMany(docsToInsert);
    return { plan: claimed.toObject(), sessions: inserted };
  } catch (err) {
    await StudyPlan.updateOne(
      { _id: planId, userId, status: 'ACCEPTED' },
      { $set: { status: 'DRAFT' }, $unset: { acceptedAt: 1 } }
    );
    throw err;
  }
};

exports.rejectDraftPlan = async (planId, userId) => {
  const plan = await StudyPlan.findOne({ _id: planId, userId });
  if (!plan) throw new AppError('Study plan not found', 404, 'NOT_FOUND');
  if (plan.status === 'REJECTED') return plan.toObject();
  if (plan.status !== 'DRAFT') {
    throw new AppError(`Cannot reject a study plan with status ${plan.status}`, 409, 'INVALID_PLAN_TRANSITION');
  }
  plan.status = 'REJECTED';
  plan.rejectedAt = new Date();
  await plan.save();
  return plan.toObject();
};

/**
 * Legacy bulk accept endpoint: validates every session atomically and rejects the batch
 * if any session conflicts, is in the past, or references unauthorized IDs (never silently skips).
 */
exports.acceptSessions = async (userId, sessions) => {
  if (!Array.isArray(sessions) || sessions.length === 0) {
    throw new AppError('No sessions provided to accept', 400, 'EMPTY_PLAN');
  }

  const dates = [...new Set(sessions.map((s) => s.date))];
  const [subjects, tasks, existingSessions] = await Promise.all([
    Subject.find({ userId }).lean(),
    Task.find({ userId }).lean(),
    StudySession.find({ userId, date: { $in: dates } }).lean()
  ]);

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const validation = validateCandidateSessions({
    sessions,
    subjectMap: new Map(subjects.map((s) => [s._id.toString(), s])),
    taskMap: new Map(tasks.map((t) => [t._id.toString(), t])),
    existingSessionsByDate: existingByDate,
    rejectPastDates: true
  });

  if (validation.conflicts.length > 0) {
    throw new AppError(
      `Cannot accept sessions: ${validation.conflicts[0].reason}`,
      409,
      'SCHEDULE_CONFLICT',
      { conflicts: validation.conflicts }
    );
  }

  const docs = validation.validSessions.map((s) => ({
    ...s,
    userId,
    source: 'ai',
    done: false
  }));
  return StudySession.insertMany(docs);
};
