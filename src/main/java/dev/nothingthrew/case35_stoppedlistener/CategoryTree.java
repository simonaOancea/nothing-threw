package dev.nothingthrew.case35_stoppedlistener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/** Reads a category path such as "(books(fiction(crime)))" and remembers how deep each one was. */
@Component
public class CategoryTree {

    private final List<Integer> depths = new CopyOnWriteArrayList<>();
    private final AtomicInteger calls = new AtomicInteger();

    public void add(String path) {
        calls.incrementAndGet();
        depths.add(depthOf(path, 0));
    }

    // Recursive, one call per level. A path that is nested deeply enough ends in a StackOverflowError.
    private static int depthOf(String path, int from) {
        int open = path.indexOf('(', from);
        return open < 0 ? 0 : 1 + depthOf(path, open + 1);
    }

    public List<Integer> depths() {
        return List.copyOf(depths);
    }

    public int calls() {
        return calls.get();
    }

    public void reset() {
        depths.clear();
        calls.set(0);
    }
}
