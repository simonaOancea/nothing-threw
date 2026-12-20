package dev.nothingthrew.case11_async;

import org.springframework.scheduling.annotation.EnableAsync;

// The switch for @Async. Deliberately not a @Configuration, so the other cases run without it.
// A test adds it with @Import.
@EnableAsync
public class AsyncSwitchedOn {
}
