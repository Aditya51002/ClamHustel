const express = require('express');
const router = express.Router();
const controller = require('./schedule.controller');
const {
  createSessionSchema,
  generateScheduleSchema,
  acceptScheduleSchema,
  planIdParamSchema,
  updateDraftPlanSchema,
  acceptPlanSchema,
  sessionIdParamSchema,
  updateSessionSchema,
  startSessionSchema,
  completeSessionSchema,
  rescheduleSessionSchema,
  extendSessionSchema,
  accountabilitySummarySchema
} = require('./schedule.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createSessionSchema), asyncHandler(controller.create))
  .get(asyncHandler(controller.getByDateRange));

router.get('/accountability/today', validate(accountabilitySummarySchema), asyncHandler(controller.getAccountabilitySummary));

router.post('/generate', validate(generateScheduleSchema), asyncHandler(controller.generate));
router.post('/accept', validate(acceptScheduleSchema), asyncHandler(controller.accept));

router.get('/plans', asyncHandler(controller.listPlans));
router.get('/plans/:planId', validate(planIdParamSchema), asyncHandler(controller.getPlan));
router.patch('/plans/:planId', validate(updateDraftPlanSchema), asyncHandler(controller.updateDraftPlan));
router.post('/plans/:planId/accept', validate(acceptPlanSchema), asyncHandler(controller.acceptPlan));
router.post('/plans/:planId/reject', validate(planIdParamSchema), asyncHandler(controller.rejectPlan));

router.post('/:id/start', validate(startSessionSchema), asyncHandler(controller.startSession));
router.post('/:id/complete', validate(completeSessionSchema), asyncHandler(controller.completeSession));
router.post('/:id/miss', validate(sessionIdParamSchema), asyncHandler(controller.missSession));
router.post('/:id/cancel', validate(sessionIdParamSchema), asyncHandler(controller.cancelSession));
router.post('/:id/reschedule', validate(rescheduleSessionSchema), asyncHandler(controller.rescheduleSession));
router.post('/:id/extend', validate(extendSessionSchema), asyncHandler(controller.extendSession));
router.get('/:id/reward', validate(sessionIdParamSchema), asyncHandler(controller.getSessionReward));

router.route('/:id')
  .patch(validate(updateSessionSchema), asyncHandler(controller.update))
  .delete(validate(sessionIdParamSchema), asyncHandler(controller.remove));

module.exports = router;
