package dev.nothingthrew.case23_switches;

import org.springframework.resilience.annotation.EnableResilientMethods;

// The switch for @Retryable and @ConcurrencyLimit, new in Spring Framework 7.
// Deliberately not a @Configuration: a test adds it with @Import.
@EnableResilientMethods
public class ResilienceSwitchedOn {
}
