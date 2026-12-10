const crypto = require('crypto');
const mongoose = require('mongoose');
const StudySession = require('./studySession.model');
const StudyPlan = require('./studyPlan.model');
const Subject = require('../subjects/subject.model');
const Task = require('../tasks/task.model');
const LearningProfile = require('../learningProfile/learningProfile.model');
const User = require('../users/user.model');
const aiClient = require('../ai/aiClient');
const studyPlanContextService = require('./studyPlanContext.service');
const xpService = require('../gamification/xp.service');
const gamificationConfig = require('../gamification/gamificationConfig');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');
const config = require('../../config');
const AppError = require('../../utils/AppError');

const ACTIVE_EXCLUDED_STATUSES = ['CANCELLED', 'MISSED'];

const toIsoDate = (date) => date.toISOString().slice(0, 10);

const normalizeWeekday = (day) => (day === 7 ? 0 : ((day % 7) + 7) % 7);

const dateToWeekday = (isoDate) => new Date(`${isoDate}T00:00:00Z`).getUTCDay();

const addDaysIso = (isoDate, deltaDays) => {
  const dt = new Date(`${isoDate}T00:00:00Z`);
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return toIsoDate(dt);
};

function sanitizeTimeZone(timeZone) {
  if (!timeZone || typeof timeZone !== 'string') return 'UTC';
  try {
    Intl.DateTimeFormat('en-US', { timeZone });
    return timeZone;
  } catch {
    return 'UTC';
  }
}

function zonedWallToUtc(isoDate, minuteOfDay, timeZone = 'UTC') {
  const [y, m, d] = String(isoDate).slice(0, 10).split('-').map(Number);
  const hh = Math.floor(minuteOfDay / 60);
  const mm = minuteOfDay % 60;
  const targetUtcGuess = Date.UTC(y, m - 1, d, hh, mm, 0, 0);
  const safeZone = sanitizeTimeZone(timeZone);
  if (safeZone === 'UTC') return new Date(targetUtcGuess);

  const getOffsetMs = (utcMs) => {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone: safeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23'
    }).formatToParts(new Date(utcMs));
    const map = {};
    for (const part of parts) {
      if (part.type !== 'literal') map[part.type] = Number(part.value);
    }
    const asUtc = Date.UTC(map.year, map.month - 1, map.day, map.hour, map.minute, map.second, 0);
    return asUtc - utcMs;
  };

  const offset1 = getOffsetMs(targetUtcGuess);
  const firstPass = targetUtcGuess - offset1;
  const offset2 = getOffsetMs(firstPass);
  return new Date(targetUtcGuess - offset2);
}

function getTodayInZone(timeZone = 'UTC', now = new Date()) {
  const safeZone = sanitizeTimeZone(timeZone);
  if (safeZone === 'UTC') return toIsoDate(now);
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: safeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(now);
  const map = {};
  for (const part of parts) {
    if (part.type !== 'literal') map[part.type] = part.value;
  }
  return `${map.year}-${map.month}-${map.day}`;
}

function resolveScheduledBounds(session, fallbackTimeZone = 'UTC') {
  const tz = sanitizeTimeZone(session.timezone || fallbackTimeZone);
  const scheduledStartAt = session.scheduledStartAt
    ? new Date(session.scheduledStartAt)
    : zonedWallToUtc(session.date, Number(session.startMin) || 0, tz);
  const durationMs = Math.max(1, Number(session.durationMin) || 1) * 60000;
  const scheduledEndAt = session.scheduledEndAt
    ? new Date(session.scheduledEndAt)
    : new Date(scheduledStartAt.getTime() + durationMs);
  return { scheduledStartAt, scheduledEndAt, timezone: tz };
}

function resolveEffectiveStatus(session) {
  if (session.status && StudySession.STATUSES.includes(session.status)) {
    return session.status;
  }
  return session.done ? 'COMPLETED' : 'SCHEDULED';
}

function computeLateStartMinutes(scheduledStartAt, actualStartedAt) {
  if (!scheduledStartAt || !actualStartedAt) return 0;
  const diffMs = new Date(actualStartedAt).getTime() - new Date(scheduledStartAt).getTime();
  return Math.max(0, Math.floor(diffMs / 60000));
}

function computePotentialSessionXp(durationMin, lateStartMinutes = 0) {
  return xpService.computeXp(
    {
      eventType: eventTypes.STUDY_SESSION_COMPLETED,
      scheduledDurationMin: durationMin,
      lateStartMinutes
    },
    gamificationConfig.xpRules
  );
}

function enrichSession(sessionDoc, fallbackTimeZone = 'UTC', now = new Date()) {
  const obj = typeof sessionDoc.toObject === 'function' ? sessionDoc.toObject() : { ...sessionDoc };
  const status = resolveEffectiveStatus(obj);
  const { scheduledStartAt, scheduledEndAt, timezone } = resolveScheduledBounds(obj, fallbackTimeZone);
  const graceMs = Math.max(0, Number(config.STUDY_SESSION_MISS_GRACE_MINUTES) || 60) * 60000;

  let lateStartMinutes = Number(obj.lateStartMinutes) || 0;
  if (status === 'SCHEDULED') {
    lateStartMinutes = computeLateStartMinutes(scheduledStartAt, now);
  }

  let potentialXp = 0;
  if (status === 'COMPLETED') {
    potentialXp = Number(obj.xpEarned) || 0;
  } else if (status === 'SCHEDULED' || status === 'IN_PROGRESS') {
    potentialXp = computePotentialSessionXp(obj.durationMin, lateStartMinutes);
  }

  const requiresAttention =
    (status === 'SCHEDULED' || status === 'IN_PROGRESS') &&
    now.getTime() >= scheduledEndAt.getTime() &&
    now.getTime() < scheduledEndAt.getTime() + graceMs;

  return {
    ...obj,
    status,
    done: status === 'COMPLETED',
    timezone,
    scheduledStartAt: scheduledStartAt.toISOString(),
    scheduledEndAt: scheduledEndAt.toISOString(),
    lateStartMinutes: obj.actualStartedAt ? Number(obj.lateStartMinutes) || 0 : 0,
    prospectiveLateStartMinutes: lateStartMinutes,
    xpEarned: Number(obj.xpEarned) || 0,
    xpAwarded: Boolean(obj.xpAwarded),
    potentialXp,
    baseXp: Number(gamificationConfig.xpRules?.STUDY_SESSION_COMPLETED?.base) || 20,
    requiresAttention
  };
}

const slotsOverlap = (startA, durA, startB, durB) => {
  const endA = startA + durA;
  const endB = startB + durB;
  return startA < endB && endA > startB;
};

const violatesBreakGap = (startA, durA, startB, durB, breakMinutes) => {
  if (!breakMinutes || breakMinutes <= 0) return false;
  const endA = startA + durA;
  const endB = startB + durB;
  if (endA <= startB) return startB - endA < breakMinutes;
  if (endB <= startA) return startA - endB < breakMinutes;
  return false;
};

const checkOverlap = async (userId, date, startMin, durationMin, excludeId = null) => {
  const sessions = await StudySession.find({
    userId,
    date,
    status: { $nin: ACTIVE_EXCLUDED_STATUSES },
    ...(excludeId ? { _id: { $ne: excludeId } } : {})
  }).lean();

  return sessions.some((s) => slotsOverlap(startMin, durationMin, s.startMin, s.durationMin));
};

async function getUserTimeZone(userId) {
  const user = await User.findById(userId).select('timezone').lean();
  return sanitizeTimeZone(user?.timezone);
}

/**
 * Transitions expired overdue sessions to MISSED once the configured grace window passes,
 * and flags recently ended incomplete sessions as requiring attention.
 */
async function reconcileOverdueSessions(userId, now = new Date(), userTimeZone = null) {
  const tz = userTimeZone || await getUserTimeZone(userId);
  const graceMs = Math.max(0, Number(config.STUDY_SESSION_MISS_GRACE_MINUTES) || 60) * 60000;
  const todayInZone = getTodayInZone(tz, now);
  const upperDateBound = addDaysIso(todayInZone, 1);

  const openSessions = await StudySession.find({
    userId,
    date: { $lte: upperDateBound },
    done: { $ne: true },
    $or: [
      { status: { $in: ['SCHEDULED', 'IN_PROGRESS'] } },
      { status: { $exists: false } },
      { status: null }
    ]
  });

  for (const session of openSessions) {
    const status = resolveEffectiveStatus(session);
    if (status === 'COMPLETED' || status === 'MISSED' || status === 'CANCELLED') continue;

    const { scheduledStartAt, scheduledEndAt, timezone } = resolveScheduledBounds(session, tz);
    if (!session.scheduledStartAt || !session.scheduledEndAt || !session.timezone) {
      session.scheduledStartAt = scheduledStartAt;
      session.scheduledEndAt = scheduledEndAt;
      session.timezone = timezone;
    }

    if (now.getTime() >= scheduledEndAt.getTime() + graceMs) {
      session.status = 'MISSED';
      session.missedAt = now;
      session.requiresAttention = false;
      session.done = false;
      session.xpEarned = 0;
      session.xpAwarded = false;
      await session.save();
    } else if (now.getTime() >= scheduledEndAt.getTime()) {
      if (!session.requiresAttention) {
        session.requiresAttention = true;
        await session.save();
      }
    }
  }
}

function resolveTaskSelection({
  openUserTasks,
  selectedSubjects,
  includeExistingTasks = true,
  taskIds = undefined,
  taskSelectionMode = undefined
}) {
  const userTaskMap = new Map(openUserTasks.map((t) => [t._id.toString(), t]));
  const mode = taskSelectionMode || (!includeExistingTasks
    ? 'NONE'
    : (Array.isArray(taskIds) ? 'SELECTED' : 'ALL'));

  if (mode === 'NONE') {
    return { mode: 'NONE', selectedTasks: [] };
  }

  if (mode === 'SELECTED') {
    const requestedIds = Array.isArray(taskIds) ? taskIds : [];
    const missingTasks = requestedIds.filter((id) => !userTaskMap.has(String(id)));
    if (missingTasks.length > 0) {
      throw new AppError('One or more selected tasks were not found for this user', 400, 'INVALID_TASK_ID', { missingTasks });
    }
    return {
      mode: 'SELECTED',
      selectedTasks: requestedIds.map((id) => userTaskMap.get(String(id)))
    };
  }

  const selectedSubjectSet = new Set(selectedSubjects.map((s) => s._id.toString()));
  return {
    mode: 'ALL',
    selectedTasks: openUserTasks.filter((t) => !t.subjectId || selectedSubjectSet.has(t.subjectId.toString()))
  };
}

function deriveEffectivePlannerPreferences({
  useLearningProfile = true,
  profile = null,
  preferredSessionMinutes = undefined,
  breakMinutes = undefined,
  preferredStudyPeriod = undefined
}) {
  if (useLearningProfile && profile) {
    return {
      preferredSessionMinutes: profile.preferredSessionMin || preferredSessionMinutes || 50,
      breakMinutes: profile.preferredBreakMin ?? breakMinutes ?? 10,
      preferredStudyPeriod: profile.peakFocusPeriod || preferredStudyPeriod || 'flexible'
    };
  }
  return {
    preferredSessionMinutes: preferredSessionMinutes || 50,
    breakMinutes: breakMinutes ?? 10,
    preferredStudyPeriod: preferredStudyPeriod || 'flexible'
  };
}

/**
 * Validates candidate sessions strictly against ownership, time bounds, availability windows,
 * exam dates, daily limits (including existing active sessions), minimum breaks, internal
 * overlaps, and already persisted active schedule slots.
 */
function validateCandidateSessions({
  sessions,
  subjectMap,
  taskMap,
  existingSessionsByDate,
  availability = [],
  maxDailyMinutes = null,
  breakMinutes = 0,
  startDate = null,
  horizonDays = null,
  targetExamDate = null,
  subjectExamDates = {},
  rejectPastDates = false,
  todayIsoOverride = null
}) {
  const todayIso = todayIsoOverride || toIsoDate(new Date());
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

  if (existingSessionsByDate) {
    existingSessionsByDate.forEach((list, dateKey) => {
      const existingActiveMin = list
        .filter((s) => !ACTIVE_EXCLUDED_STATUSES.includes(resolveEffectiveStatus(s)))
        .reduce((acc, s) => acc + (Number(s.durationMin) || 0), 0);
      if (existingActiveMin > 0) {
        dailyTotals.set(dateKey, existingActiveMin);
      }
    });
  }

  const minBreak = Math.max(0, Number(breakMinutes) || 0);
  const indexed = sessions
    .map((raw, index) => ({ raw, index }))
    .sort((a, b) => {
      const dateCmp = String(a.raw?.date || '').localeCompare(String(b.raw?.date || ''));
      if (dateCmp !== 0) return dateCmp;
      return (Number(a.raw?.startMin) || 0) - (Number(b.raw?.startMin) || 0);
    });

  indexed.forEach(({ raw, index }) => {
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

    const persistedOnDate = (existingSessionsByDate?.get(date) || []).filter(
      (s) => !ACTIVE_EXCLUDED_STATUSES.includes(resolveEffectiveStatus(s))
    );
    if (persistedOnDate.some((s) => slotsOverlap(startMin, durationMin, s.startMin, s.durationMin))) {
      conflicts.push({ index, date, reason: `Session on ${date} overlaps an existing scheduled session.` });
      return;
    }

    const draftOnDate = acceptedByDate.get(date) || [];
    if (draftOnDate.some((s) => slotsOverlap(startMin, durationMin, s.startMin, s.durationMin))) {
      conflicts.push({ index, date, reason: `Session on ${date} overlaps another session in this plan.` });
      return;
    }

    if (minBreak > 0) {
      const breakConflict =
        persistedOnDate.some((s) => violatesBreakGap(startMin, durationMin, s.startMin, s.durationMin, minBreak)) ||
        draftOnDate.some((s) => violatesBreakGap(startMin, durationMin, s.startMin, s.durationMin, minBreak));
      if (breakConflict) {
        conflicts.push({
          index,
          date,
          reason: `Session on ${date} leaves less than the required ${minBreak} min break between consecutive sessions.`
        });
        return;
      }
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
    validSessions.push({ index, cleaned });
  });

  validSessions.sort((a, b) => a.index - b.index);
  conflicts.sort((a, b) => a.index - b.index);
  conflicts.forEach((c) => {
    if (!warnings.includes(c.reason)) warnings.push(c.reason);
  });

  return { validSessions: validSessions.map((v) => v.cleaned), conflicts, warnings };
}

exports.create = async (userId, data) => {
  const [subject, tz] = await Promise.all([
    Subject.findOne({ _id: data.subjectId, userId }).lean(),
    getUserTimeZone(userId)
  ]);
  if (!subject) throw new AppError('Subject not found', 404, 'NOT_FOUND');

  if (data.taskId) {
    const task = await Task.findOne({ _id: data.taskId, userId }).lean();
    if (!task) throw new AppError('Task not found', 404, 'NOT_FOUND');
  }

  if (await checkOverlap(userId, data.date, data.startMin, data.durationMin)) {
    throw new AppError('Study session overlaps with an existing session', 400, 'OVERLAP_ERROR');
  }

  const scheduledStartAt = zonedWallToUtc(data.date, data.startMin, tz);
  const scheduledEndAt = new Date(scheduledStartAt.getTime() + data.durationMin * 60000);

  const created = await StudySession.create({
    ...data,
    userId,
    source: 'manual',
    status: 'SCHEDULED',
    done: false,
    timezone: tz,
    scheduledStartAt,
    scheduledEndAt,
    lateStartMinutes: 0,
    xpEarned: 0,
    xpAwarded: false,
    requiresAttention: false
  });
  return enrichSession(created, tz);
};

exports.getByDateRange = async (userId, fromDate, toDate) => {
  const tz = await getUserTimeZone(userId);
  await reconcileOverdueSessions(userId, new Date(), tz);

  const filter = { userId };
  if (fromDate || toDate) {
    filter.date = {};
    if (fromDate) filter.date.$gte = fromDate;
    if (toDate) filter.date.$lte = toDate;
  }
  const rows = await StudySession.find(filter).sort({ date: 1, startMin: 1 }).lean();
  const now = new Date();
  return rows.map((row) => enrichSession(row, tz, now));
};

exports.update = async (id, userId, data) => {
  const session = await StudySession.findOne({ _id: id, userId });
  if (!session) return null;

  const status = resolveEffectiveStatus(session);
  if (status === 'COMPLETED') {
    if (data.done === false || data.date || data.startMin !== undefined || data.durationMin !== undefined) {
      throw new AppError('Completed study sessions cannot be modified or reopened', 409, 'INVALID_SESSION_TRANSITION');
    }
    return enrichSession(session, session.timezone || 'UTC');
  }
  if (status === 'CANCELLED') {
    throw new AppError('Cancelled study sessions cannot be modified', 409, 'INVALID_SESSION_TRANSITION');
  }
  if (status === 'MISSED') {
    throw new AppError('Missed study sessions must be rescheduled explicitly', 409, 'INVALID_SESSION_TRANSITION');
  }

  // Delegate legacy { done: true } updates through validated completion lifecycle so XP ledger stays consistent
  if (data.done === true && Object.keys(data).length === 1) {
    const completed = await exports.completeSession(id, userId);
    return completed.session;
  }

  const date = data.date || session.date;
  const startMin = data.startMin !== undefined ? data.startMin : session.startMin;
  const durationMin = data.durationMin !== undefined ? data.durationMin : session.durationMin;

  if (await checkOverlap(userId, date, startMin, durationMin, id)) {
    throw new AppError('Study session overlaps with an existing session', 400, 'OVERLAP_ERROR');
  }

  const tz = await getUserTimeZone(userId);
  const updateFields = { ...data };
  if (data.date || data.startMin !== undefined || data.durationMin !== undefined) {
    const scheduledStartAt = zonedWallToUtc(date, startMin, tz);
    updateFields.timezone = tz;
    updateFields.scheduledStartAt = scheduledStartAt;
    updateFields.scheduledEndAt = new Date(scheduledStartAt.getTime() + durationMin * 60000);
    updateFields.requiresAttention = false;
  }

  const updated = await StudySession.findOneAndUpdate({ _id: id, userId }, updateFields, { new: true });
  return enrichSession(updated, tz);
};

exports.remove = async (id, userId) => StudySession.findOneAndDelete({ _id: id, userId });

exports.startSession = async (id, userId, options = {}, now = new Date()) => {
  const existing = await StudySession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const tz = existing.timezone || await getUserTimeZone(userId);
  const status = resolveEffectiveStatus(existing);
  if (status === 'COMPLETED') {
    throw new AppError('Completed study session cannot be started again', 409, 'INVALID_SESSION_TRANSITION');
  }
  if (status === 'MISSED') {
    throw new AppError('Missed study session must be rescheduled before starting', 409, 'INVALID_SESSION_TRANSITION');
  }
  if (status === 'CANCELLED') {
    throw new AppError('Cancelled study session cannot be started', 409, 'INVALID_SESSION_TRANSITION');
  }

  const { scheduledStartAt, scheduledEndAt } = resolveScheduledBounds(existing, tz);
  const graceMs = Math.max(0, Number(config.STUDY_SESSION_MISS_GRACE_MINUTES) || 60) * 60000;
  if (now.getTime() >= scheduledEndAt.getTime() + graceMs) {
    await StudySession.updateOne(
      { _id: id, userId, status: { $in: ['SCHEDULED', 'IN_PROGRESS', null] } },
      { $set: { status: 'MISSED', missedAt: now, requiresAttention: false, done: false, xpEarned: 0, xpAwarded: false } }
    );
    throw new AppError('Study session window has expired and is marked missed', 409, 'SESSION_EXPIRED');
  }

  const focusSessionId = options?.focusSessionId || null;

  if (status === 'IN_PROGRESS') {
    if (focusSessionId && String(existing.focusSessionId || '') !== String(focusSessionId)) {
      const linked = await StudySession.findOneAndUpdate(
        { _id: id, userId, status: 'IN_PROGRESS' },
        { $set: { focusSessionId } },
        { new: true }
      );
      return enrichSession(linked || existing, tz, now);
    }
    return enrichSession(existing, tz, now);
  }

  const lateStartMinutes = computeLateStartMinutes(scheduledStartAt, now);
  const updateSet = {
    status: 'IN_PROGRESS',
    timezone: tz,
    scheduledStartAt,
    scheduledEndAt,
    actualStartedAt: now,
    lateStartMinutes,
    done: false,
    ...(focusSessionId ? { focusSessionId } : {})
  };

  const started = await StudySession.findOneAndUpdate(
    {
      _id: id,
      userId,
      done: { $ne: true },
      $or: [{ status: 'SCHEDULED' }, { status: { $exists: false } }, { status: null }]
    },
    { $set: updateSet },
    { new: true }
  );

  if (!started) {
    const latest = await StudySession.findOne({ _id: id, userId });
    if (latest && resolveEffectiveStatus(latest) === 'IN_PROGRESS') {
      return enrichSession(latest, tz, now);
    }
    throw new AppError('Study session could not be transitioned to IN_PROGRESS', 409, 'INVALID_SESSION_TRANSITION');
  }

  return enrichSession(started, tz, now);
};

exports.completeSession = async (id, userId, options = {}, now = new Date()) => {
  const existing = await StudySession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const tz = existing.timezone || await getUserTimeZone(userId);
  const status = resolveEffectiveStatus(existing);

  if (status === 'COMPLETED') {
    return {
      session: enrichSession(existing, tz, now),
      xpEarned: Number(existing.xpEarned) || 0,
      xpAwarded: Boolean(existing.xpAwarded),
      duplicate: true
    };
  }
  if (status === 'MISSED' || status === 'CANCELLED') {
    throw new AppError(`Cannot complete a ${status} study session`, 409, 'INVALID_SESSION_TRANSITION');
  }

  const { scheduledStartAt, scheduledEndAt } = resolveScheduledBounds(existing, tz);
  const effectiveStartedAt = existing.actualStartedAt
    ? new Date(existing.actualStartedAt)
    : (now.getTime() < scheduledStartAt.getTime() ? now : scheduledStartAt);
  const lateStartMinutes = existing.actualStartedAt
    ? (Number(existing.lateStartMinutes) || computeLateStartMinutes(scheduledStartAt, effectiveStartedAt))
    : 0;

  const xpEarned = computePotentialSessionXp(existing.durationMin, lateStartMinutes);
  const focusSessionId = options?.focusSessionId || existing.focusSessionId || null;

  const updateSet = {
    status: 'COMPLETED',
    done: true,
    timezone: tz,
    scheduledStartAt,
    scheduledEndAt,
    actualStartedAt: effectiveStartedAt,
    completedAt: now,
    lateStartMinutes,
    xpEarned,
    xpAwarded: true,
    requiresAttention: false,
    ...(focusSessionId ? { focusSessionId } : {})
  };

  let completedDoc;
  if (supportsTransactions()) {
    const dbSession = await mongoose.startSession();
    try {
      await dbSession.withTransaction(async () => {
        const claimed = await StudySession.findOneAndUpdate(
          {
            _id: id,
            userId,
            done: { $ne: true },
            $or: [
              { status: { $in: ['SCHEDULED', 'IN_PROGRESS'] } },
              { status: { $exists: false } },
              { status: null }
            ]
          },
          { $set: updateSet },
          { new: true, session: dbSession }
        );
        if (!claimed) {
          throw new AppError('Study session was already completed or transitioned', 409, 'INVALID_SESSION_TRANSITION');
        }
        await xpService.awardXp(
          userId,
          eventTypes.STUDY_SESSION_COMPLETED,
          String(id),
          { scheduledDurationMin: existing.durationMin, lateStartMinutes },
          dbSession
        );
        completedDoc = claimed;
      });
    } catch (err) {
      if (err instanceof AppError && err.code === 'INVALID_SESSION_TRANSITION') {
        const latest = await StudySession.findOne({ _id: id, userId });
        if (latest && resolveEffectiveStatus(latest) === 'COMPLETED') {
          return {
            session: enrichSession(latest, tz, now),
            xpEarned: Number(latest.xpEarned) || 0,
            xpAwarded: Boolean(latest.xpAwarded),
            duplicate: true
          };
        }
      }
      throw err;
    } finally {
      await dbSession.endSession();
    }
  } else {
    const claimed = await StudySession.findOneAndUpdate(
      {
        _id: id,
        userId,
        done: { $ne: true },
        $or: [
          { status: { $in: ['SCHEDULED', 'IN_PROGRESS'] } },
          { status: { $exists: false } },
          { status: null }
        ]
      },
      { $set: updateSet },
      { new: true }
    );
    if (!claimed) {
      const latest = await StudySession.findOne({ _id: id, userId });
      if (latest && resolveEffectiveStatus(latest) === 'COMPLETED') {
        return {
          session: enrichSession(latest, tz, now),
          xpEarned: Number(latest.xpEarned) || 0,
          xpAwarded: Boolean(latest.xpAwarded),
          duplicate: true
        };
      }
      throw new AppError('Study session could not be completed', 409, 'INVALID_SESSION_TRANSITION');
    }

    try {
      await xpService.awardXp(
        userId,
        eventTypes.STUDY_SESSION_COMPLETED,
        String(id),
        { scheduledDurationMin: existing.durationMin, lateStartMinutes }
      );
    } catch (err) {
      await StudySession.updateOne(
        { _id: id, userId, status: 'COMPLETED' },
        {
          $set: {
            status: status,
            done: false,
            xpEarned: 0,
            xpAwarded: false
          },
          $unset: { completedAt: 1 }
        }
      );
      throw err;
    }
    completedDoc = claimed;
  }

  // If this session completes all non-cancelled sessions for a linked task, mark the task done without double XP
  if (completedDoc.taskId) {
    const remainingForTask = await StudySession.exists({
      userId,
      taskId: completedDoc.taskId,
      _id: { $ne: completedDoc._id },
      status: { $in: ['SCHEDULED', 'IN_PROGRESS'] }
    });
    if (!remainingForTask) {
      await Task.updateOne(
        { _id: completedDoc.taskId, userId, status: { $ne: 'done' } },
        { $set: { status: 'done', completedAt: now } }
      );
    }
  }

  eventBus.emit(eventTypes.STUDY_SESSION_COMPLETED, {
    userId,
    sessionId: String(completedDoc._id),
    scheduledDurationMin: completedDoc.durationMin,
    lateStartMinutes,
    xpEarned,
    skipXp: true // already awarded above; a second insert would abort the listener's transaction
  });

  return {
    session: enrichSession(completedDoc, tz, now),
    xpEarned,
    xpAwarded: true,
    duplicate: false
  };
};

exports.missSession = async (id, userId, now = new Date()) => {
  const existing = await StudySession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const tz = existing.timezone || await getUserTimeZone(userId);
  const status = resolveEffectiveStatus(existing);

  if (status === 'COMPLETED' || status === 'CANCELLED') {
    throw new AppError(`Cannot mark a ${status} study session as missed`, 409, 'INVALID_SESSION_TRANSITION');
  }
  if (status === 'MISSED') {
    return enrichSession(existing, tz, now);
  }

  const missed = await StudySession.findOneAndUpdate(
    { _id: id, userId, status: { $in: ['SCHEDULED', 'IN_PROGRESS', null] } },
    {
      $set: {
        status: 'MISSED',
        missedAt: now,
        done: false,
        xpEarned: 0,
        xpAwarded: false,
        requiresAttention: false
      }
    },
    { new: true }
  );
  return enrichSession(missed || existing, tz, now);
};

exports.cancelSession = async (id, userId, now = new Date()) => {
  const existing = await StudySession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const tz = existing.timezone || await getUserTimeZone(userId);
  const status = resolveEffectiveStatus(existing);

  if (status === 'COMPLETED') {
    throw new AppError('Completed study sessions cannot be cancelled', 409, 'INVALID_SESSION_TRANSITION');
  }
  if (status === 'CANCELLED') {
    return enrichSession(existing, tz, now);
  }

  const cancelled = await StudySession.findOneAndUpdate(
    { _id: id, userId, status: { $ne: 'COMPLETED' } },
    {
      $set: {
        status: 'CANCELLED',
        cancelledAt: now,
        done: false,
        xpEarned: 0,
        xpAwarded: false,
        requiresAttention: false
      }
    },
    { new: true }
  );
  return enrichSession(cancelled || existing, tz, now);
};

exports.rescheduleSession = async (id, userId, { date, startMin, durationMin }, now = new Date()) => {
  const existing = await StudySession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const status = resolveEffectiveStatus(existing);
  if (status === 'COMPLETED' || status === 'CANCELLED') {
    throw new AppError(`Cannot reschedule a ${status} study session`, 409, 'INVALID_SESSION_TRANSITION');
  }

  const nextDuration = durationMin !== undefined ? Number(durationMin) : existing.durationMin;
  if (!Number.isInteger(startMin) || startMin < 0 || startMin >= 1440 || nextDuration <= 0 || startMin + nextDuration > 1440) {
    throw new AppError('Rescheduled time slot is outside 00:00–24:00 bounds', 400, 'INVALID_TIME_SLOT');
  }

  const tz = await getUserTimeZone(userId);
  const todayInZone = getTodayInZone(tz, now);
  if (date < todayInZone) {
    throw new AppError(`Cannot reschedule session to a past date (${date})`, 400, 'INVALID_START_DATE');
  }

  if (await checkOverlap(userId, date, startMin, nextDuration, id)) {
    throw new AppError('Rescheduled study session overlaps with an existing active session', 400, 'OVERLAP_ERROR');
  }

  const scheduledStartAt = zonedWallToUtc(date, startMin, tz);
  const scheduledEndAt = new Date(scheduledStartAt.getTime() + nextDuration * 60000);
  const { scheduledStartAt: prevStartAt, scheduledEndAt: prevEndAt } = resolveScheduledBounds(existing, tz);

  const rescheduled = await StudySession.findOneAndUpdate(
    { _id: id, userId, status: { $in: ['SCHEDULED', 'IN_PROGRESS', 'MISSED', null] } },
    {
      $set: {
        originalDate: existing.originalDate || existing.date,
        originalStartMin: existing.originalStartMin ?? existing.startMin,
        originalDurationMin: existing.originalDurationMin ?? existing.durationMin,
        originalScheduledStartAt: existing.originalScheduledStartAt || prevStartAt,
        originalScheduledEndAt: existing.originalScheduledEndAt || prevEndAt,
        date,
        startMin,
        durationMin: nextDuration,
        timezone: tz,
        scheduledStartAt,
        scheduledEndAt,
        status: 'SCHEDULED',
        done: false,
        actualStartedAt: null,
        missedAt: null,
        lateStartMinutes: 0,
        xpEarned: 0,
        xpAwarded: false,
        requiresAttention: false,
        adjustmentReason: 'MANUAL_RESCHEDULE',
        lastRescheduledAt: now
      },
      $inc: { rescheduledCount: 1 },
      $push: {
        adjustmentHistory: {
          previousDate: existing.date,
          previousStartMin: existing.startMin,
          previousDurationMin: existing.durationMin,
          newDate: date,
          newStartMin: startMin,
          newDurationMin: nextDuration,
          reason: 'MANUAL_RESCHEDULE',
          adjustedAt: now
        }
      }
    },
    { new: true }
  );
  return enrichSession(rescheduled, tz, now);
};

exports.extendSession = async (
  id,
  userId,
  { extensionMin, autoAdjustUpcoming = true, clientEventId = null } = {},
  now = new Date()
) => {
  const existing = await StudySession.findOne({ _id: id, userId });
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const tz = existing.timezone || await getUserTimeZone(userId);
  if (clientEventId && existing.lastExtensionEventId === clientEventId) {
    return {
      session: enrichSession(existing, tz, now),
      shiftedSessions: [],
      conflicts: [],
      duplicate: true
    };
  }

  const status = resolveEffectiveStatus(existing);
  if (status === 'COMPLETED' || status === 'CANCELLED' || status === 'MISSED') {
    throw new AppError(`Cannot extend a ${status} study session`, 409, 'INVALID_SESSION_TRANSITION');
  }

  const safeExtension = Math.max(1, Math.min(120, Number(extensionMin) || 20));
  const { scheduledStartAt: prevStartAt, scheduledEndAt: prevEndAt } = resolveScheduledBounds(existing, tz);
  const newDurationMin = (Number(existing.durationMin) || 1) + safeExtension;
  const newEndAt = new Date(prevStartAt.getTime() + newDurationMin * 60000);

  const extended = await StudySession.findOneAndUpdate(
    { _id: id, userId, status: { $in: ['SCHEDULED', 'IN_PROGRESS', null] } },
    {
      $set: {
        originalDate: existing.originalDate || existing.date,
        originalStartMin: existing.originalStartMin ?? existing.startMin,
        originalDurationMin: existing.originalDurationMin ?? existing.durationMin,
        originalScheduledStartAt: existing.originalScheduledStartAt || prevStartAt,
        originalScheduledEndAt: existing.originalScheduledEndAt || prevEndAt,
        durationMin: newDurationMin,
        scheduledStartAt: prevStartAt,
        scheduledEndAt: newEndAt,
        requiresAttention: false,
        adjustmentReason: 'SESSION_EXTENDED',
        ...(clientEventId ? { lastExtensionEventId: clientEventId } : {})
      },
      $inc: {
        extensionMinutes: safeExtension,
        extensionCount: 1
      },
      $push: {
        adjustmentHistory: {
          previousDate: existing.date,
          previousStartMin: existing.startMin,
          previousDurationMin: existing.durationMin,
          newDate: existing.date,
          newStartMin: existing.startMin,
          newDurationMin,
          reason: 'SESSION_EXTENDED',
          adjustedAt: now
        }
      }
    },
    { new: true }
  );

  const shiftedSessions = [];
  const conflicts = [];

  if (autoAdjustUpcoming && extended) {
    const weekday = dateToWeekday(existing.date);
    let availabilityForDay = [];
    if (existing.planId) {
      const plan = await StudyPlan.findOne({ _id: existing.planId, userId }).select('availability').lean();
      if (plan && Array.isArray(plan.availability)) {
        availabilityForDay = plan.availability.filter((w) => normalizeWeekday(w.day) === weekday);
      }
    }

    const upcoming = await StudySession.find({
      userId,
      date: existing.date,
      _id: { $ne: existing._id },
      done: { $ne: true },
      startMin: { $gte: existing.startMin },
      $or: [
        { status: 'SCHEDULED' },
        { status: { $exists: false } },
        { status: null }
      ]
    }).sort({ startMin: 1 });

    let cursorEndMin = extended.startMin + extended.durationMin;
    for (const candidate of upcoming) {
      if (candidate.startMin >= cursorEndMin) {
        cursorEndMin = candidate.startMin + candidate.durationMin;
        continue;
      }

      const desiredStartMin = cursorEndMin;
      const desiredEndMin = desiredStartMin + candidate.durationMin;
      const withinDay = desiredEndMin <= 1440;
      const withinAvailability = availabilityForDay.length === 0 ||
        availabilityForDay.some((w) => desiredStartMin >= w.startMin && desiredEndMin <= w.endMin);

      if (!withinDay || !withinAvailability) {
        conflicts.push({
          sessionId: String(candidate._id),
          title: candidate.title || candidate.goal || 'Study session',
          currentStartMin: candidate.startMin,
          desiredStartMin,
          desiredEndMin,
          reason: !withinDay
            ? 'Shifting this session would extend past the end of the day.'
            : 'Shifting this session conflicts with your scheduled study availability.'
        });
        continue;
      }

      const candTz = candidate.timezone || tz;
      const { scheduledStartAt: cPrevStart, scheduledEndAt: cPrevEnd } = resolveScheduledBounds(candidate, candTz);
      const cNewStart = zonedWallToUtc(candidate.date, desiredStartMin, candTz);
      const cNewEnd = new Date(cNewStart.getTime() + candidate.durationMin * 60000);

      const updatedCand = await StudySession.findOneAndUpdate(
        { _id: candidate._id, userId, status: { $in: ['SCHEDULED', null] } },
        {
          $set: {
            originalDate: candidate.originalDate || candidate.date,
            originalStartMin: candidate.originalStartMin ?? candidate.startMin,
            originalDurationMin: candidate.originalDurationMin ?? candidate.durationMin,
            originalScheduledStartAt: candidate.originalScheduledStartAt || cPrevStart,
            originalScheduledEndAt: candidate.originalScheduledEndAt || cPrevEnd,
            startMin: desiredStartMin,
            scheduledStartAt: cNewStart,
            scheduledEndAt: cNewEnd,
            lateStartMinutes: 0,
            requiresAttention: false,
            adjustmentReason: 'PREVIOUS_SESSION_EXTENDED',
            lastRescheduledAt: now
          },
          $inc: { rescheduledCount: 1 },
          $push: {
            adjustmentHistory: {
              previousDate: candidate.date,
              previousStartMin: candidate.startMin,
              previousDurationMin: candidate.durationMin,
              newDate: candidate.date,
              newStartMin: desiredStartMin,
              newDurationMin: candidate.durationMin,
              reason: 'PREVIOUS_SESSION_EXTENDED',
              adjustedAt: now
            }
          }
        },
        { new: true }
      );
      if (updatedCand) {
        shiftedSessions.push(enrichSession(updatedCand, candTz, now));
      }
      cursorEndMin = desiredEndMin;
    }
  }

  return {
    session: enrichSession(extended, tz, now),
    shiftedSessions,
    conflicts,
    duplicate: false
  };
};

exports.getSessionReward = async (id, userId, now = new Date()) => {
  const existing = await StudySession.findOne({ _id: id, userId }).lean();
  if (!existing) throw new AppError('Study session not found', 404, 'NOT_FOUND');

  const tz = existing.timezone || await getUserTimeZone(userId);
  const enriched = enrichSession(existing, tz, now);
  const rule = gamificationConfig.xpRules?.STUDY_SESSION_COMPLETED || { base: 20, intervals: 4 };
  return {
    sessionId: String(enriched._id),
    status: enriched.status,
    baseXp: Number(rule.base) || 20,
    intervals: Number(rule.intervals) || 4,
    lateStartMinutes: enriched.status === 'SCHEDULED'
      ? enriched.prospectiveLateStartMinutes
      : enriched.lateStartMinutes,
    potentialXp: enriched.potentialXp,
    xpEarned: enriched.xpEarned,
    xpAwarded: enriched.xpAwarded
  };
};

exports.getAccountabilitySummary = async (userId, queryDate = null, now = new Date()) => {
  const tz = await getUserTimeZone(userId);
  await reconcileOverdueSessions(userId, now, tz);

  const targetDate = queryDate || getTodayInZone(tz, now);
  const docs = await StudySession.find({
    userId,
    date: targetDate,
    status: { $ne: 'CANCELLED' }
  }).sort({ startMin: 1 }).lean();

  const enriched = docs.map((d) => enrichSession(d, tz, now));

  const upcomingSessions = enriched.filter((s) => s.status === 'SCHEDULED' && !s.requiresAttention);
  const activeSessions = enriched.filter((s) => s.status === 'IN_PROGRESS' && !s.requiresAttention);
  const attentionSessions = enriched.filter((s) => s.requiresAttention);
  const completedSessions = enriched.filter((s) => s.status === 'COMPLETED');
  const missedSessions = enriched.filter((s) => s.status === 'MISSED');

  const xpEarnedToday = completedSessions.reduce((acc, s) => acc + (s.xpEarned || 0), 0);
  const potentialXpRemaining = [...upcomingSessions, ...activeSessions, ...attentionSessions]
    .reduce((acc, s) => acc + (s.potentialXp || 0), 0);
  const remainingPlannedMinutes = [...upcomingSessions, ...activeSessions, ...attentionSessions]
    .reduce((acc, s) => acc + (s.durationMin || 0), 0);

  const nextUpcoming = upcomingSessions.find((s) => new Date(s.scheduledStartAt).getTime() >= now.getTime())
    || upcomingSessions[0]
    || null;
  const nextSessionCountdownSeconds = nextUpcoming
    ? Math.max(0, Math.floor((new Date(nextUpcoming.scheduledStartAt).getTime() - now.getTime()) / 1000))
    : null;

  return {
    date: targetDate,
    timezone: tz,
    upcomingSessions,
    activeSession: activeSessions[0] || null,
    activeSessions,
    attentionSessions,
    completedSessions,
    missedSessions,
    xpEarnedToday,
    potentialXpRemaining,
    remainingPlannedMinutes,
    nextSessionCountdownSeconds
  };
};

/**
 * Generates an AI study plan proposal and stores it as a DRAFT StudyPlan without modifying the active schedule.
 */
exports.generateAiPreview = async (userId, options) => {
  const tz = await getUserTimeZone(userId);
  const todayIso = getTodayInZone(tz);
  const {
    startDate = todayIso,
    horizonDays = 7,
    targetExamDate = null,
    subjectIds = null,
    subjectExamDates = {},
    subjectPriorities = {},
    taskIds = undefined,
    taskSelectionMode = undefined,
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
  const { mode: resolvedTaskMode, selectedTasks } = resolveTaskSelection({
    openUserTasks,
    selectedSubjects,
    includeExistingTasks,
    taskIds,
    taskSelectionMode
  });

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
    StudySession.find({
      userId,
      date: { $gte: startDate, $lte: endDate },
      status: { $nin: ACTIVE_EXCLUDED_STATUSES }
    }).lean(),
    studyPlanContextService.buildStudyPlanContext(userId, { useLearningProfile, includeMoodContext })
  ]);

  const {
    preferredSessionMinutes: effectiveSessionMinutes,
    breakMinutes: effectiveBreakMinutes,
    preferredStudyPeriod: effectiveStudyPeriod
  } = deriveEffectivePlannerPreferences({
    useLearningProfile,
    profile,
    preferredSessionMinutes,
    breakMinutes,
    preferredStudyPeriod
  });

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
    if (typeof resolvedParentId !== "undefined" && resolvedParentId && s.planId?.toString() === resolvedParentId.toString()) return; if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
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
    breakMinutes: effectiveBreakMinutes,
    startDate,
    horizonDays,
    targetExamDate,
    subjectExamDates,
    rejectPastDates: true,
    todayIsoOverride: todayIso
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
      taskSelectionMode: resolvedTaskMode,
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

  const tz = await getUserTimeZone(userId);
  const subjects = await Subject.find({ userId }).lean();
  const tasks = await Task.find({ userId }).lean();
  const dates = [...new Set(proposedSessions.map((s) => s.date))];
  const existingSessions = await StudySession.find({
    userId,
    date: { $in: dates },
    status: { $nin: ACTIVE_EXCLUDED_STATUSES }
  }).lean();

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (typeof resolvedParentId !== "undefined" && resolvedParentId && s.planId?.toString() === resolvedParentId.toString()) return; if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const validation = validateCandidateSessions({
    sessions: proposedSessions,
    subjectMap: new Map(subjects.map((s) => [s._id.toString(), s])),
    taskMap: new Map(tasks.map((t) => [t._id.toString(), t])),
    existingSessionsByDate: existingByDate,
    availability: plan.inputConfig?.availability || [],
    maxDailyMinutes: plan.inputConfig?.maxDailyMinutes ?? null,
    breakMinutes: plan.inputConfig?.breakMinutes ?? 0,
    targetExamDate: plan.inputConfig?.targetExamDate || null,
    subjectExamDates: plan.inputConfig?.subjectExamDates || {},
    rejectPastDates: true,
    todayIsoOverride: getTodayInZone(tz)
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

  const tz = await getUserTimeZone(userId);
  const [subjects, tasks, existingSessions] = await Promise.all([
    Subject.find({ userId }).lean(),
    Task.find({ userId }).lean(),
    StudySession.find({
      userId,
      date: { $in: [...new Set(candidateSessions.map((s) => s.date))] },
      status: { $nin: ACTIVE_EXCLUDED_STATUSES }
    }).lean()
  ]);

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (typeof resolvedParentId !== "undefined" && resolvedParentId && s.planId?.toString() === resolvedParentId.toString()) return; if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const validation = validateCandidateSessions({
    sessions: candidateSessions,
    subjectMap: new Map(subjects.map((s) => [s._id.toString(), s])),
    taskMap: new Map(tasks.map((t) => [t._id.toString(), t])),
    existingSessionsByDate: existingByDate,
    availability: plan.inputConfig?.availability || [],
    maxDailyMinutes: plan.inputConfig?.maxDailyMinutes ?? null,
    breakMinutes: plan.inputConfig?.breakMinutes ?? 0,
    targetExamDate: plan.inputConfig?.targetExamDate || null,
    subjectExamDates: plan.inputConfig?.subjectExamDates || {},
    rejectPastDates: true,
    todayIsoOverride: getTodayInZone(tz)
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
  const docsToInsert = validation.validSessions.map((s) => {
    const scheduledStartAt = zonedWallToUtc(s.date, s.startMin, tz);
    return {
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
      status: 'SCHEDULED',
      done: false,
      timezone: tz,
      scheduledStartAt,
      scheduledEndAt: new Date(scheduledStartAt.getTime() + s.durationMin * 60000),
      lateStartMinutes: 0,
      xpEarned: 0,
      xpAwarded: false,
      requiresAttention: false
    };
  });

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
        result = { plan: claimed.toObject(), sessions: inserted.map((d) => enrichSession(d, tz, now)) };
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
    return { plan: claimed.toObject(), sessions: inserted.map((d) => enrichSession(d, tz, now)) };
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

  const tz = await getUserTimeZone(userId);
  const dates = [...new Set(sessions.map((s) => s.date))];
  const [subjects, tasks, existingSessions] = await Promise.all([
    Subject.find({ userId }).lean(),
    Task.find({ userId }).lean(),
    StudySession.find({
      userId,
      date: { $in: dates },
      status: { $nin: ACTIVE_EXCLUDED_STATUSES }
    }).lean()
  ]);

  const existingByDate = new Map();
  existingSessions.forEach((s) => {
    if (typeof resolvedParentId !== "undefined" && resolvedParentId && s.planId?.toString() === resolvedParentId.toString()) return; if (!existingByDate.has(s.date)) existingByDate.set(s.date, []);
    existingByDate.get(s.date).push(s);
  });

  const validation = validateCandidateSessions({
    sessions,
    subjectMap: new Map(subjects.map((s) => [s._id.toString(), s])),
    taskMap: new Map(tasks.map((t) => [t._id.toString(), t])),
    existingSessionsByDate: existingByDate,
    rejectPastDates: true,
    todayIsoOverride: getTodayInZone(tz)
  });

  if (validation.conflicts.length > 0) {
    throw new AppError(
      `Cannot accept sessions: ${validation.conflicts[0].reason}`,
      409,
      'SCHEDULE_CONFLICT',
      { conflicts: validation.conflicts }
    );
  }

  const docs = validation.validSessions.map((s) => {
    const scheduledStartAt = zonedWallToUtc(s.date, s.startMin, tz);
    return {
      ...s,
      userId,
      source: 'ai',
      status: 'SCHEDULED',
      done: false,
      timezone: tz,
      scheduledStartAt,
      scheduledEndAt: new Date(scheduledStartAt.getTime() + s.durationMin * 60000),
      lateStartMinutes: 0,
      xpEarned: 0,
      xpAwarded: false,
      requiresAttention: false
    };
  });
  const inserted = await StudySession.insertMany(docs);
  return inserted.map((d) => enrichSession(d, tz));
};

exports._internal = {
  zonedWallToUtc,
  getTodayInZone,
  computeLateStartMinutes,
  computePotentialSessionXp,
  enrichSession,
  resolveTaskSelection,
  deriveEffectivePlannerPreferences,
  validateCandidateSessions,
  reconcileOverdueSessions,
  violatesBreakGap
};
