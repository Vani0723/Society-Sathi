package com.societystaff.model;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * When staff may be booked to work in a flat: cooks and maids 7 AM - 9 PM, repair workers 9 AM - 9 PM.
 */
public final class WorkHours {

    public static final LocalTime HOME_HELP_START = LocalTime.of(7, 0);
    public static final LocalTime REPAIR_START = LocalTime.of(9, 0);
    public static final LocalTime END = LocalTime.of(21, 0);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("h:mm a");

    private WorkHours() {
    }

    public static boolean isRepair(StaffCategory c) {
        return c != StaffCategory.COOK && c != StaffCategory.MAID;
    }

    public static LocalTime start(StaffCategory c) {
        return isRepair(c) ? REPAIR_START : HOME_HELP_START;
    }

    public static LocalTime end(StaffCategory c) {
        return END;
    }

    /** A visit may start from the opening time until 9 PM. */
    public static boolean allows(StaffCategory c, LocalTime t) {
        return !t.isBefore(start(c)) && !t.isAfter(end(c));
    }

    public static String describe(StaffCategory c) {
        return (isRepair(c) ? "Repair workers" : "Cooks and maids") + " can be booked from "
                + FMT.format(start(c)).toUpperCase() + " to " + FMT.format(end(c)).toUpperCase();
    }

    public static String time(LocalTime t) {
        return FMT.format(t).toUpperCase();
    }
}
