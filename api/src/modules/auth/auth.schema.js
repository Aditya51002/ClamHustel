const { z } = require('zod');

// We don't read config here directly to avoid cyclic dependencies or complex setups in schema parsing
// if we strictly wanted dynamic values we could, but static min length of 8 is fine for zod.
exports.registerSchema = z.object({
  body: z.object({
    name: z.string().min(1, 'Name is required'),
    email: z.string().email('Invalid email'),
    password: z.string().min(8, 'Password must be at least 8 characters')
  })
});

exports.loginSchema = z.object({
  body: z.object({
    email: z.string().email(),
    password: z.string().min(1)
  })
});

exports.refreshSchema = z.object({
  body: z.object({
    refreshToken: z.string().min(1)
  })
});

exports.logoutSchema = z.object({
  body: z.object({
    refreshToken: z.string().min(1)
  })
});
