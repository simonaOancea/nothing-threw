package dev.nothingthrew.case11_async.loud;

import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.AsyncConfigurer;

// A handler of your own instead of the logging default. Deliberately not a @Configuration: a test adds it with @Import.
public class RecordAsyncFailures {

    @Bean
    AsyncFailures asyncFailures() {
        return new AsyncFailures();
    }

    @Bean
    AsyncConfigurer recordAsyncFailures(AsyncFailures failures) {
        return new AsyncConfigurer() {
            @Override
            public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
                return (exception, method, parameters) ->
                        failures.record(method.getName() + ": " + exception.getMessage());
            }
        };
    }
}
