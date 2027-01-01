# Android's calendar provider wakes clearcal for reminders

clearcal sets no alarms for the **Reminders** of **Events**. The calendar provider sends `ACTION_EVENT_REMINDER` when one is due, and this broadcast also reaches an app that is not running. So clearcal needs no permission for exact alarms.

Measured on 2026-12-23 on the emulator with Android 16, one run each, with an event in a local test calendar:

| Case | Delay |
| --- | --- |
| app open | 0 s |
| app ended with `am kill` | 8 s |
| app ended, device forced into deep idle | 13 s |
| app ended, calendar with `VISIBLE = 0` | not woken within 22 s |

Which **Reminders** are due clearcal computes itself from events and reminders (Timo, 2026-12-23). It does not read or change the provider's table `CalendarAlerts`: all calendar apps share it.

The provider plans only the next reminder (and those up to a minute later). On Android 16 it did not plan again after that one was due, so the following reminder stayed away until the calendar changed, the phone restarted or its own check every six hours (measured on 2027-01-01 on an emulator with 0.2). Since 0.3 clearcal therefore asks it to plan after every check, by updating a reminder id that does not exist. This changes no data. The provider's own address `schedule_alarms_remove` is not used: it also plans past reminders again, and clearcal would wake itself in a loop.

## Consequences

- A calendar hidden on the phone but shown in clearcal gets no reminders. The form says so.
- clearcal also looks for due reminders after a restart, when the clock is set and when it is opened, so nothing that was missed gets lost.
- Birthdays keep their own alarm (ADR 0008), because their events carry no reminder.
- Real devices with aggressive battery savers were not measured.
