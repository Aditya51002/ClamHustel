const { z } = require('zod');

exports.chatSchema = z.object({
  body: z.object({
    message: z.string().min(1)
  })
});
