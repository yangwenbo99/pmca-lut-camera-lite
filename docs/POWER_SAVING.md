# Native sleep/wake and power-cycle launch

**0.1.24 update:** the owner requested including the first-launch-after-power-off
issue. A resumed paused/closing Activity now relaunches once after complete camera
teardown, rather than finishing without replacement. Explicit Exit is excluded.
See [control/resume fixes](CONTROLS3.md). Hardware validation is still required;
camera-service readiness after power-on is a separate unconfirmed possibility.
Native timeout settings and wake-key registration remain unchanged.

## Historical 0.1.23 decision

Owner report after 0.1.22: A7 II stays awake with the app running; NEX-5R's screen
goes completely black and waking returns to the stock camera. This strongly
suggests Sony native automatic power-off rather than simple display dimming;
no sleep/wake journal has yet confirmed the precise firmware sequence.

Both bodies receive Android `FLAG_KEEP_SCREEN_ON`. The app does not explicitly
inhibit Sony's native power-saving timer. Legacy bodies use firmware-managed
display output, while modern bodies use Sony graphics APIs. The difference in
observed behaviour is not evidence that either display path controls native sleep.

0.1.23 lifecycle: `onPause()` closes the camera session. The app advertises no
automatic-wake resume keys; resuming an already-closing Activity finishes it.
This is consistent with returning to the stock camera. Reliable automatic wake
would require Sony-specific resume registration, safe session/process reopening,
and checks during capture/store on both bodies.

**Owner decision: document and defer; do not investigate or change sleep/wake
handling in this round.** Accept returning to the stock camera and relaunch the
app. Increasing the native camera's power-saving timeout may reduce interruptions.
No native timeout is written or persisted by the app. This remains a lifecycle
limitation, not a completed M2 control feature.
