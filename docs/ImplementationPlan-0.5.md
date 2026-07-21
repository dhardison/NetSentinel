# NetSentinel 0.5 Implementation Plan

## Implemented in this revision

- Active HTTPS reachability test.
- DNS response timing.
- Public IP lookup.
- IPv4/IPv6 address-family inspection.
- Widget gallery and setup guidance.
- Provider confidence model.
- Reusable security-score module.
- Unit tests for scoring and confidence rules.

## Deferred deliberately

Room migration remains deferred until this revision compiles and installs successfully. The existing SharedPreferences timeline remains functional. The migration will be isolated in the next milestone so database setup and schema generation do not obscure UI or diagnostics failures.

## Verification gates

1. `testDebugUnitTest` passes.
2. `compileDebugKotlin` passes.
3. `assembleDebug` passes.
4. APK installs and launches.
5. Diagnostics complete without a crash.
6. Widget gallery opens from More.
7. Widget refresh still functions.
