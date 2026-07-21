# NetSentinel 0.4 implementation plan

## Visual foundation

- Keep the approved dark navy and bright green identity consistent across devices.
- Disable Material You dynamic color for the branded theme.
- Use green for healthy/verified states, blue for informational actions, amber for warnings, and red for critical failures.
- Preserve Material 3 spacing, typography, touch targets, and accessibility semantics.

## Widget milestone

- Compact widget: VPN state, transport, refresh.
- Medium widget: compact content plus WireGuard and Tailscale actions.
- Large widget: medium content plus security score, IP, DNS, and updated time.
- Select the layout from launcher-reported widget dimensions.
- Refresh on resize and manual action.
- Keep provider claims cautious until provider-specific state is available.

## Next development slices

1. Add widget configuration and a preview screen inside the app.
2. Persist network events with Room rather than preferences/in-memory storage.
3. Implement active HTTPS, DNS timing, and public-IP diagnostics.
4. Add status-confidence models for WireGuard and Tailscale.
5. Add automated UI and widget tests.
6. Add release signing only after CI and device smoke tests are green.

## Acceptance criteria

- GitHub Actions compiles `assembleDebug` successfully.
- Compact, medium, and large widget sizes render without crashes.
- Widget buttons open/request the expected provider action.
- Dark theme visibly matches the approved green/navy direction.
- Light theme remains readable.
- No screen claims provider ownership from generic VPN state alone.
