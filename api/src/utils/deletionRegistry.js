const models = [];

module.exports = {
  registerModel: (model) => models.push(model),
  deleteAllOwnedByUser: async (userId, session) => {
    for (const model of models) {
      await model.deleteMany({ userId }, { session });
    }
  }
};
