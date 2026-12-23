package johnsmith.configoverhauled.impl.client.mods.drop;

/**
 * Minimum finding severity required to trigger the Quit Game reminder when mods were dropped
 * during the current session.
 */
public enum DropReminderLevel {
    /** Remind on any dropped-mod note (INFO, WARNING, or ERROR). */
    ALL,
    /** Remind when at least one WARNING or ERROR was recorded. */
    WARNING,
    /** Remind only when at least one ERROR was recorded. */
    ERROR,
    /** Never show the Quit Game reminder. */
    OFF
}
