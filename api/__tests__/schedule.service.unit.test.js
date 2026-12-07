jest.mock('../src/config', () => ({
  PORT: '3000',
  MONGO_URI: 'mongodb://localhost:27017/test',
  JWT_ACCESS_SECRET: 'test-access-secret-123',
  JWT_REFRESH_SECRET: 'test-refresh-secret-123',
  AI_SERVICE_URL: 'http://localhost:8000',
  AI_SERVICE_KEY: 'test-service-key-123',
  AI_TIMEOUT_MS: 70000,
  STUDY_SESSION_MISS_GRACE_MINUTES: 60
}));

const scheduleService = require('../src/modules/schedules/schedule.service');
const StudySession = require('../src/modules/schedules/studySession.model');
const User = require('../src/modules/users/user.model');
const Task = require('../src/modules/tasks/task.model');
const xpService = require('../src/modules/gamification/xp.service');
const eventBus = require('../src/events/bus');
const eventTypes = require('../src/events/types');
const taskService = require('../src/modules/tasks/task.service');

jest.mock('../src/modules/schedules/studySession.model');
jest.mock('../src/modules/users/user.model');
jest.mock('../src/modules/tasks/task.model');
jest.mock('../src/modules/gamification/xp.service', () => {
  const actual = jest.requireActual('../src/modules/gamification/xp.service');
  return {
    ...actual,
    awardXp: jest.fn().mockResolvedValue({ awarded: true, amount: 15, duplicate: false })
  };
});
jest.mock('../src/events/bus', () => ({
  emit: jest.fn(),
  on: jest.fn()
}));

const {
  zonedWallToUtc,
  computeLateStartMinutes,
  computePotentialSessionXp,
  resolveTaskSelection,
  deriveEffectivePlannerPreferences,
  validateCandidateSessions,
  reconcileOverdueSessions
} = scheduleService._internal;

describe('Schedule lifecycle, validation, and accountability unit tests', () => {
  const userId = '507f1f77bcf86cd799439011';
  const subjectId = '507f1f77bcf86cd799439021';
  const sessionId = '507f1f77bcf86cd799439031';

  beforeEach(() => {
    jest.clearAllMocks();
    StudySession.findOne.mockReset();
    StudySession.findOneAndUpdate.mockReset();
    StudySession.STATUSES = ['SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'MISSED', 'CANCELLED'];
    User.findById.mockReturnValue({
      select: jest.fn().mockReturnValue({
        lean: jest.fn().mockResolvedValue({ timezone: 'Asia/Kolkata' })
      })
    });
    Task.updateOne.mockResolvedValue({ modifiedCount: 0 });
    StudySession.exists.mockResolvedValue(null);
  });

  describe('Timezone lateness & XP curve', () => {
    it('compares zoned wall time to UTC timestamp consistently', () => {
      // 10:00 AM IST = 04:30 UTC
      const scheduledUtc = zonedWallToUtc('2026-12-08', 600, 'Asia/Kolkata');
      expect(scheduledUtc.toISOString()).toBe('2026-12-08T04:30:00.000Z');

      // Student starts 40 minutes late (10:40 AM IST = 05:10 UTC)
      const actualUtc = new Date('2026-12-08T05:10:00.000Z');
      const lateMin = computeLateStartMinutes(scheduledUtc, actualUtc);
      expect(lateMin).toBe(40);
      expect(computePotentialSessionXp(120, lateMin)).toBe(15);
    });

    it('awards 15 XP for a 40-min late start on a 120-min session and stays idempotent on repeat completion', async () => {
      const scheduledStartAt = new Date('2026-12-08T04:30:00.000Z');
      const scheduledEndAt = new Date('2026-12-08T06:30:00.000Z');
      const actualStartedAt = new Date('2026-12-08T05:10:00.000Z');

      StudySession.findOne
        .mockResolvedValueOnce({
          _id: sessionId,
          userId,
          subjectId,
          date: '2026-12-08',
          startMin: 600,
          durationMin: 120,
          timezone: 'Asia/Kolkata',
          status: 'SCHEDULED',
          done: false,
          scheduledStartAt,
          scheduledEndAt
        })
        .mockResolvedValueOnce({
          _id: sessionId,
          userId,
          subjectId,
          date: '2026-12-08',
          startMin: 600,
          durationMin: 120,
          timezone: 'Asia/Kolkata',
          status: 'IN_PROGRESS',
          done: false,
          scheduledStartAt,
          scheduledEndAt,
          actualStartedAt,
          lateStartMinutes: 40
        })
        .mockResolvedValueOnce({
          _id: sessionId,
          userId,
          subjectId,
          date: '2026-12-08',
          startMin: 600,
          durationMin: 120,
          timezone: 'Asia/Kolkata',
          status: 'COMPLETED',
          done: true,
          scheduledStartAt,
          scheduledEndAt,
          actualStartedAt,
          completedAt: scheduledEndAt,
          lateStartMinutes: 40,
          xpEarned: 15,
          xpAwarded: true
        });

      StudySession.findOneAndUpdate
        .mockImplementationOnce((_f, u) => Promise.resolve({ _id: sessionId, userId, subjectId, date: '2026-12-08', startMin: 600, durationMin: 120, ...u.$set }))
        .mockImplementationOnce((_f, u) => Promise.resolve({ _id: sessionId, userId, subjectId, date: '2026-12-08', startMin: 600, durationMin: 120, ...u.$set }));

      const started = await scheduleService.startSession(sessionId, userId, {}, actualStartedAt);
      expect(started.status).toBe('IN_PROGRESS');
      expect(started.lateStartMinutes).toBe(40);
      expect(started.potentialXp).toBe(15);

      const completed = await scheduleService.completeSession(sessionId, userId, {}, scheduledEndAt);
      expect(completed.xpEarned).toBe(15);
      expect(completed.xpAwarded).toBe(true);
      expect(completed.duplicate).toBe(false);
      expect(xpService.awardXp).toHaveBeenCalledTimes(1);
      expect(xpService.awardXp).toHaveBeenCalledWith(
        userId,
        eventTypes.STUDY_SESSION_COMPLETED,
        sessionId,
        { scheduledDurationMin: 120, lateStartMinutes: 40 }
      );
      expect(eventBus.emit).toHaveBeenCalledWith(
        eventTypes.STUDY_SESSION_COMPLETED,
        expect.objectContaining({ sessionId, xpEarned: 15 })
      );

      // Repeat completion returns idempotently without awarding XP again
      const duplicate = await scheduleService.completeSession(sessionId, userId, {}, scheduledEndAt);
      expect(duplicate.duplicate).toBe(true);
      expect(duplicate.xpEarned).toBe(15);
      expect(xpService.awardXp).toHaveBeenCalledTimes(1);
    });

    it('rejects completing or restarting a MISSED session until explicitly rescheduled', async () => {
      StudySession.findOne.mockResolvedValue({
        _id: sessionId,
        userId,
        subjectId,
        date: '2026-12-08',
        startMin: 600,
        durationMin: 60,
        status: 'MISSED',
        done: false,
        xpEarned: 0
      });

      await expect(scheduleService.completeSession(sessionId, userId)).rejects.toMatchObject({
        statusCode: 409,
        code: 'INVALID_SESSION_TRANSITION'
      });
      await expect(scheduleService.startSession(sessionId, userId)).rejects.toMatchObject({
        statusCode: 409,
        code: 'INVALID_SESSION_TRANSITION'
      });
      expect(xpService.awardXp).not.toHaveBeenCalled();
    });

    it('transitions overdue incomplete sessions past miss grace window to MISSED with 0 XP', async () => {
      const save = jest.fn().mockResolvedValue(true);
      const doc = {
        _id: sessionId,
        userId,
        date: '2026-12-08',
        startMin: 600,
        durationMin: 60,
        timezone: 'UTC',
        status: 'SCHEDULED',
        done: false,
        requiresAttention: false,
        scheduledStartAt: new Date('2026-12-08T10:00:00.000Z'),
        scheduledEndAt: new Date('2026-12-08T11:00:00.000Z'),
        save
      };
      StudySession.find.mockResolvedValue([doc]);

      // 75 min after scheduledEndAt (> default 60 min grace)
      await reconcileOverdueSessions(userId, new Date('2026-12-08T12:15:00.000Z'), 'UTC');
      expect(doc.status).toBe('MISSED');
      expect(doc.xpEarned).toBe(0);
      expect(doc.xpAwarded).toBe(false);
      expect(save).toHaveBeenCalledTimes(1);
    });
  });

  describe('AI Planner constraint & bug fixes', () => {
    const subjects = [{ _id: { toString: () => subjectId }, name: 'Math', difficulty: 4 }];
    const tasks = [
      { _id: { toString: () => '507f1f77bcf86cd799439041' }, title: 'Task 1', subjectId },
      { _id: { toString: () => '507f1f77bcf86cd799439042' }, title: 'Task 2', subjectId }
    ];

    it('distinguishes ALL, SELECTED with empty array (NONE), and explicit NONE task selection', () => {
      expect(resolveTaskSelection({
        openUserTasks: tasks,
        selectedSubjects: subjects,
        includeExistingTasks: true,
        taskIds: undefined
      }).selectedTasks).toHaveLength(2);

      // Empty array explicitly means 0 tasks selected (previously fell back to ALL)
      expect(resolveTaskSelection({
        openUserTasks: tasks,
        selectedSubjects: subjects,
        includeExistingTasks: true,
        taskIds: [],
        taskSelectionMode: 'SELECTED'
      }).selectedTasks).toHaveLength(0);

      expect(resolveTaskSelection({
        openUserTasks: tasks,
        selectedSubjects: subjects,
        includeExistingTasks: true,
        taskIds: [],
        taskSelectionMode: undefined
      }).selectedTasks).toHaveLength(0);

      expect(resolveTaskSelection({
        openUserTasks: tasks,
        selectedSubjects: subjects,
        includeExistingTasks: false,
        taskIds: ['507f1f77bcf86cd799439041']
      }).selectedTasks).toHaveLength(0);
    });

    it('includes existing active sessions in daily study limit checks and skips cancelled/missed', () => {
      const subjectMap = new Map([[subjectId, { name: 'Math' }]]);
      const existingByDate = new Map([[
        '2026-12-09',
        [
          { startMin: 540, durationMin: 90, status: 'SCHEDULED' },
          { startMin: 720, durationMin: 60, status: 'CANCELLED' }
        ]
      ]]);

      const result = validateCandidateSessions({
        sessions: [
          { subjectId, date: '2026-12-09', startMin: 660, durationMin: 60, goal: 'Exceeds 120m' },
          { subjectId, date: '2026-12-09', startMin: 780, durationMin: 30, goal: 'Fits remaining 30m' }
        ],
        subjectMap,
        taskMap: new Map(),
        existingSessionsByDate: existingByDate,
        maxDailyMinutes: 120,
        breakMinutes: 10,
        todayIsoOverride: '2026-12-08'
      });

      expect(result.validSessions).toHaveLength(1);
      expect(result.validSessions[0].durationMin).toBe(30);
      expect(result.conflicts[0].reason).toContain('daily limit of 120 min');
    });

    it('enforces breakMinutes gap between consecutive candidate and existing sessions', () => {
      const subjectMap = new Map([[subjectId, { name: 'Math' }]]);
      const existingByDate = new Map([[
        '2026-12-09',
        [{ startMin: 540, durationMin: 60, status: 'SCHEDULED' }]
      ]]);

      const result = validateCandidateSessions({
        sessions: [
          { subjectId, date: '2026-12-09', startMin: 605, durationMin: 45, goal: '5 min break violates 15 min' },
          { subjectId, date: '2026-12-09', startMin: 620, durationMin: 45, goal: '20 min break ok' },
          { subjectId, date: '2026-12-09', startMin: 670, durationMin: 45, goal: '5 min gap after candidate' }
        ],
        subjectMap,
        taskMap: new Map(),
        existingSessionsByDate: existingByDate,
        breakMinutes: 15,
        todayIsoOverride: '2026-12-08'
      });

      expect(result.validSessions).toHaveLength(1);
      expect(result.validSessions[0].startMin).toBe(620);
      expect(result.conflicts).toHaveLength(2);
      expect(result.conflicts[0].reason).toContain('15 min break');
    });

    it('respects learning profile toggle without overwriting manual preferences when disabled', () => {
      const profile = { peakFocusPeriod: 'morning', preferredBreakMin: 15, preferredSessionMin: 60 };
      const withProfile = deriveEffectivePlannerPreferences({
        useLearningProfile: true,
        profile,
        preferredSessionMinutes: 30,
        breakMinutes: 5,
        preferredStudyPeriod: 'evening'
      });
      expect(withProfile).toEqual({
        preferredSessionMinutes: 60,
        breakMinutes: 15,
        preferredStudyPeriod: 'morning'
      });

      const withoutProfile = deriveEffectivePlannerPreferences({
        useLearningProfile: false,
        profile,
        preferredSessionMinutes: 30,
        breakMinutes: 5,
        preferredStudyPeriod: 'evening'
      });
      expect(withoutProfile).toEqual({
        preferredSessionMinutes: 30,
        breakMinutes: 5,
        preferredStudyPeriod: 'evening'
      });
    });

    it('prevents linked tasks from double-emitting generic task XP', async () => {
      const taskId = '507f1f77bcf86cd799439051';
      Task.findOne.mockResolvedValue({ _id: taskId, userId, status: 'todo', priority: 'high' });
      Task.findOneAndUpdate.mockResolvedValue({ _id: taskId, userId, status: 'done', priority: 'high' });
      StudySession.exists.mockResolvedValue({ _id: sessionId });

      await taskService.update(taskId, userId, { status: 'done' });
      expect(eventBus.emit).toHaveBeenCalledWith(
        eventTypes.TASK_COMPLETED,
        expect.objectContaining({ taskId, skipXp: true })
      );
    });
  });
});
