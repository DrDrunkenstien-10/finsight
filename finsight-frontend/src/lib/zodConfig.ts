import { z } from 'zod'

// Zod otherwise tests whether eval works, which the Content-Security-Policy blocks and reports.
// The test runs when a schema is created, so main.tsx imports this file before any other.
z.config({ jitless: true })
