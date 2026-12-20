package dev.nothingthrew.case13_scheduling;

import org.springframework.scheduling.annotation.EnableScheduling;

// The switch for @Scheduled. Deliberately not a @Configuration: a test adds it with @Import.
@EnableScheduling
public class SchedulingSwitchedOn {
}
