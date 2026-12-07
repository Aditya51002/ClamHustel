const mongoose = require('mongoose');
const XpLedger = require('../src/modules/gamification/xp.model');
const Streak = require('../src/modules/gamification/streak.model');
const UserChallenge = require('../src/modules/gamification/userChallenge.model');
const StudySession = require('../src/modules/schedules/studySession.model');
const PomodoroSession = require('../src/modules/pomodoro/pomodoro.model');
const QuizAttempt = require('../src/modules/quizzes/quizAttempt.model');
const MoodEntry = require('../src/modules/mood/mood.model');
const FocusSession = require('../src/modules/focus/focusSession.model');
const DistractionAttempt = require('../src/modules/focus/distractionAttempt.model');
const progressService = require('../src/modules/progress/progress.service');

jest.mock('../src/modules/gamification/xp.model');
jest.mock('../src/modules/gamification/streak.model');
jest.mock('../src/modules/gamification/userChallenge.model');
jest.mock('../src/modules/schedules/studySession.model');
jest.mock('../src/modules/pomodoro/pomodoro.model');
jest.mock('../src/modules/quizzes/quizAttempt.model');
jest.mock('../src/modules/mood/mood.model');
jest.mock('../src/modules/focus/focusSession.model');
jest.mock('../src/modules/focus/distractionAttempt.model');

describe('progress.service focusStats contract', () => {
  it('returns nested focusStats.dailyMinutes using totalMin instead of minutes', async () => {
    const userId = new mongoose.Types.ObjectId().toHexString();

    XpLedger.aggregate.mockResolvedValue([{ totalXp: 150 }]);
    Streak.find.mockReturnValue({ lean: jest.fn().mockResolvedValue([]) });
    UserChallenge.find.mockReturnValue({
      sort: jest.fn().mockReturnValue({ lean: jest.fn().mockResolvedValue([]) })
    });
    StudySession.aggregate.mockResolvedValue([]);
    PomodoroSession.aggregate.mockResolvedValue([]);
    QuizAttempt.aggregate.mockResolvedValue([]);
    QuizAttempt.find.mockReturnValue({
      sort: jest.fn().mockReturnValue({
        limit: jest.fn().mockReturnValue({
          select: jest.fn().mockReturnValue({ lean: jest.fn().mockResolvedValue([]) })
        })
      })
    });
    MoodEntry.find.mockReturnValue({
      sort: jest.fn().mockReturnValue({ lean: jest.fn().mockResolvedValue([]) })
    });
    FocusSession.find.mockReturnValue({
      lean: jest.fn().mockResolvedValue([
        { startedAt: new Date('2026-12-07T08:00:00.000Z'), actualMin: 40, completed: true, status: 'completed', distractionCount: 1 }
      ])
    });
    DistractionAttempt.aggregate.mockResolvedValue([]);

    const overview = await progressService.getOverview(userId, 7);

    expect(overview.focusStats.dailyMinutes).toEqual([
      { date: '2026-12-07', totalMin: 40, sessions: 1 }
    ]);
    expect(overview.focusStats.dailyMinutes[0]).not.toHaveProperty('minutes');
  });
});
