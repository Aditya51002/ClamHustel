const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');
const eventProcessor = require('./eventProcessor.service');

const safeHandle = (userId, eventType, sourceId, payload) => {
  eventProcessor
    .publishEvent(userId, eventType, sourceId, payload)
    .catch((err) => {
      console.error(`Gamification listener error (${eventType}):`, err);
    });
};

eventBus.on(eventTypes.TASK_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.TASK_COMPLETED, event.taskId, event);
});

eventBus.on(eventTypes.STUDY_SESSION_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.STUDY_SESSION_COMPLETED, event.sessionId, event);
});

eventBus.on(eventTypes.POMODORO_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.POMODORO_COMPLETED, event.sessionId, event);
});

eventBus.on(eventTypes.FOCUS_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.FOCUS_COMPLETED, event.sessionId, event);
});

eventBus.on(eventTypes.FOCUS_BROKEN, (event) => {
  safeHandle(event.userId, eventTypes.FOCUS_BROKEN, event.sessionId, event);
});

eventBus.on(eventTypes.QUIZ_SUBMITTED, (event) => {
  const sourceId = event.attemptId || event.quizId;
  safeHandle(event.userId, eventTypes.QUIZ_SUBMITTED, sourceId, event);
});

eventBus.on(eventTypes.DAILY_GOAL_MET, (event) => {
  safeHandle(event.userId, eventTypes.DAILY_GOAL_MET, event.date, event);
});

eventBus.on(eventTypes.MOOD_LOGGED, (event) => {
  safeHandle(event.userId, eventTypes.MOOD_LOGGED, event.moodId, event);
});

eventBus.on(eventTypes.JOURNAL_WRITTEN, (event) => {
  safeHandle(event.userId, eventTypes.JOURNAL_WRITTEN, event.journalId, event);
});

eventBus.on(eventTypes.ASSESSMENT_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.ASSESSMENT_COMPLETED, event.assessmentId, event);
});

eventBus.on(eventTypes.BREATHING_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.BREATHING_COMPLETED, event.exerciseId, event);
});

eventBus.on(eventTypes.GROUNDING_COMPLETED, (event) => {
  safeHandle(event.userId, eventTypes.GROUNDING_COMPLETED, event.exerciseId, event);
});
