const eventBus = require('../src/events/bus');
const eventTypes = require('../src/events/types');
const FocusSession = require('../src/modules/focus/focusSession.model');
const DistractionAttempt = require('../src/modules/focus/distractionAttempt.model');
const focusService = require('../src/modules/focus/focus.service');

jest.mock('../src/modules/focus/focusSession.model');
jest.mock('../src/modules/focus/distractionAttempt.model');
jest.mock('../src/events/bus', () => ({
  emit: jest.fn()
}));

describe('focus.service hardening unit tests', () => {
  const userId = '507f1f77bcf86cd799439011';
  const sessionId = '507f1f77bcf86cd799439012';

  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('caps actualMin against plannedMin and elapsed time on endSession', async () => {
    const startedAt = new Date(Date.now() - 5 * 60000);
    FocusSession.findOne.mockResolvedValue({
      _id: sessionId,
      userId,
      mode: 'strict',
      status: 'running',
      plannedMin: 25,
      startedAt,
      endedAt: null
    });
    FocusSession.findOneAndUpdate.mockImplementation((_filter, update) =>
      Promise.resolve({
        _id: sessionId,
        userId,
        mode: 'strict',
        plannedMin: 25,
        startedAt,
        ...update.$set
      })
    );

    const res = await focusService.endSession(sessionId, userId, true, 90);

    expect(res.status).toBe('completed');
    expect(res.actualMin).toBeLessThanOrEqual(7);
    expect(eventBus.emit).toHaveBeenCalledTimes(1);
    expect(eventBus.emit).toHaveBeenCalledWith(
      eventTypes.FOCUS_COMPLETED,
      expect.objectContaining({ userId, sessionId, strict: true })
    );
  });

  it('returns existing session idempotently on duplicate completion without re-emitting XP events', async () => {
    const existingCompleted = {
      _id: sessionId,
      userId,
      status: 'completed',
      completed: true,
      actualMin: 25,
      endedAt: new Date()
    };
    FocusSession.findOne.mockResolvedValue(existingCompleted);

    const res = await focusService.endSession(sessionId, userId, true, 25);

    expect(res).toBe(existingCompleted);
    expect(FocusSession.findOneAndUpdate).not.toHaveBeenCalled();
    expect(eventBus.emit).not.toHaveBeenCalled();
  });

  it('throws 409 when trying to flip a completed session to broken', async () => {
    FocusSession.findOne.mockResolvedValue({
      _id: sessionId,
      userId,
      status: 'completed',
      completed: true,
      endedAt: new Date()
    });

    await expect(focusService.endSession(sessionId, userId, false, 5)).rejects.toMatchObject({
      statusCode: 409,
      code: 'INVALID_SESSION_TRANSITION'
    });
    expect(eventBus.emit).not.toHaveBeenCalled();
  });

  it('throws 409 when recording distractions after session ended', async () => {
    FocusSession.findOne.mockResolvedValue({
      _id: sessionId,
      userId,
      status: 'completed',
      completed: true,
      endedAt: new Date()
    });

    await expect(
      focusService.batchDistractions(sessionId, userId, [
        { packageName: 'com.app', appLabel: 'App', at: new Date().toISOString() }
      ])
    ).rejects.toMatchObject({
      statusCode: 409,
      code: 'SESSION_ALREADY_ENDED'
    });
    expect(DistractionAttempt.insertMany).not.toHaveBeenCalled();
  });

  it('aggregates dailyMinutes, completedSessions, and totalDistractions in getStats', async () => {
    const day1 = new Date('2026-12-06T10:00:00.000Z');
    const day2 = new Date('2026-12-07T11:00:00.000Z');
    FocusSession.find.mockReturnValue({
      lean: jest.fn().mockResolvedValue([
        { startedAt: day1, actualMin: 25, completed: true, status: 'completed', distractionCount: 1 },
        { startedAt: day2, actualMin: 15, completed: false, status: 'broken', distractionCount: 3 }
      ])
    });
    DistractionAttempt.aggregate.mockResolvedValue([
      { _id: 'com.instagram.android', label: 'Instagram', count: 4 }
    ]);

    const stats = await focusService.getStats(userId, 500);

    expect(stats.totalMinutes).toBe(40);
    expect(stats.totalSessions).toBe(2);
    expect(stats.completedSessions).toBe(1);
    expect(stats.completionRate).toBe(50);
    expect(stats.totalDistractions).toBe(4);
    expect(stats.dailyMinutes).toEqual([
      { date: '2026-12-06', totalMin: 25, sessions: 1 },
      { date: '2026-12-07', totalMin: 15, sessions: 1 }
    ]);
    stats.dailyMinutes.forEach((entry) => {
      expect(entry).not.toHaveProperty('minutes');
    });
  });

  it('regression: accumulates same-day sessions into totalMin and sorts dailyMinutes chronologically', async () => {
    FocusSession.find.mockReturnValue({
      lean: jest.fn().mockResolvedValue([
        { startedAt: new Date('2026-12-07T18:00:00.000Z'), actualMin: 20, completed: true, status: 'completed', distractionCount: 0 },
        { startedAt: new Date('2026-12-05T09:00:00.000Z'), actualMin: 30, completed: true, status: 'completed', distractionCount: 2 },
        { startedAt: new Date('2026-12-07T08:00:00.000Z'), actualMin: 25, completed: true, status: 'completed', distractionCount: 1 }
      ])
    });
    DistractionAttempt.aggregate.mockResolvedValue([]);

    const stats = await focusService.getStats(userId, 7);

    expect(stats.dailyMinutes).toEqual([
      { date: '2026-12-05', totalMin: 30, sessions: 1 },
      { date: '2026-12-07', totalMin: 45, sessions: 2 }
    ]);
    expect(Object.keys(stats.dailyMinutes[0]).sort()).toEqual(['date', 'sessions', 'totalMin']);
  });

  it('forwards plannedSessionId on FOCUS_COMPLETED so linked planned session retains XP ownership', async () => {
    const plannedSessionId = '507f1f77bcf86cd799439099';
    FocusSession.findOne.mockResolvedValue({
      _id: sessionId,
      userId,
      mode: 'normal',
      status: 'running',
      plannedMin: 45,
      startedAt: new Date(Date.now() - 45 * 60000),
      endedAt: null,
      plannedSessionId
    });
    FocusSession.findOneAndUpdate.mockImplementation((_f, u) =>
      Promise.resolve({ _id: sessionId, userId, mode: 'normal', plannedMin: 45, plannedSessionId, ...u.$set })
    );

    await focusService.endSession(sessionId, userId, true, 45);
    expect(eventBus.emit).toHaveBeenCalledWith(
      eventTypes.FOCUS_COMPLETED,
      expect.objectContaining({ sessionId, plannedSessionId })
    );
  });

  it('deduplicates batchDistractions retries by eventId without inflating distractionCount', async () => {
    const save = jest.fn().mockResolvedValue(true);
    const sessionDoc = {
      _id: sessionId,
      userId,
      status: 'running',
      endedAt: null,
      distractionCount: 1,
      save
    };
    FocusSession.findOne.mockResolvedValue(sessionDoc);
    DistractionAttempt.find.mockReturnValue({
      lean: jest.fn().mockResolvedValue([{ eventId: 'evt-1' }])
    });
    DistractionAttempt.insertMany.mockResolvedValue([{ _id: 'd2' }]);

    const res = await focusService.batchDistractions(sessionId, userId, [
      { eventId: 'evt-1', packageName: 'com.foo', appLabel: 'Foo', at: '2026-12-07T10:00:00Z' },
      { eventId: 'evt-2', packageName: 'com.bar', appLabel: 'Bar', at: '2026-12-07T10:01:00Z' },
      { eventId: 'evt-2', packageName: 'com.bar', appLabel: 'Bar', at: '2026-12-07T10:01:00Z' }
    ]);

    expect(res.recorded).toBe(1);
    expect(res.distractionCount).toBe(2);
    expect(DistractionAttempt.insertMany).toHaveBeenCalledTimes(1);
  });
});
