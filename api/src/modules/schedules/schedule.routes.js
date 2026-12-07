const express = require('express');
const router = express.Router();
const controller = require('./schedule.controller');
const {
  createSessionSchema,
  generateScheduleSchema,
  acceptScheduleSchema,
  planIdParamSchema,
  updateDraftPlanSchema,
  acceptPlanSchema
} = require('./schedule.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createSessionSchema), asyncHandler(controller.create))
  .get(asyncHandler(controller.getByDateRange));

router.post('/generate', validate(generateScheduleSchema), asyncHandler(controller.generate));
router.post('/accept', validate(acceptScheduleSchema), asyncHandler(controller.accept));

router.get('/plans', asyncHandler(controller.listPlans));
router.get('/plans/:planId', validate(planIdParamSchema), asyncHandler(controller.getPlan));
router.patch('/plans/:planId', validate(updateDraftPlanSchema), asyncHandler(controller.updateDraftPlan));
router.post('/plans/:planId/accept', validate(acceptPlanSchema), asyncHandler(controller.acceptPlan));
router.post('/plans/:planId/reject', validate(planIdParamSchema), asyncHandler(controller.rejectPlan));

router.route('/:id')
  .patch(asyncHandler(controller.update))
  .delete(asyncHandler(controller.remove));

module.exports = router;
