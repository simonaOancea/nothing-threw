package dev.nothingthrew.case31_batch;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.nothingthrew.domain.Order;
import dev.nothingthrew.domain.OrderRepository;
import org.springframework.kafka.listener.BatchListenerFailedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderImport {

    public record Call(int lines, long atNanos) {
    }

    private final OrderRepository orders;
    private final List<Call> calls = new CopyOnWriteArrayList<>();

    OrderImport(OrderRepository orders) {
        this.orders = orders;
    }

    // One transaction for the whole batch. A line looks like "Ada,100".
    @Transactional
    public void importAll(List<String> lines) {
        calls.add(new Call(lines.size(), System.nanoTime()));
        for (String line : lines) {
            save(line);
        }
    }

    // Still one transaction for the whole batch, and it names the line that failed.
    @Transactional
    public void importAllAndNameTheBadLine(List<String> lines) {
        calls.add(new Call(lines.size(), System.nanoTime()));
        for (int i = 0; i < lines.size(); i++) {
            try {
                save(lines.get(i));
            }
            catch (Exception e) {
                throw new BatchListenerFailedException("cannot import line " + i, e, i);
            }
        }
    }

    @Transactional
    public void importOne(String line) {
        calls.add(new Call(1, System.nanoTime()));
        save(line);
    }

    private void save(String line) {
        String[] fields = line.split(",");
        orders.save(new Order(fields[0], Integer.parseInt(fields[1])));   // "Carl,12o" is not a number
    }

    /** Every call to this service, with the number of lines it was given. */
    public List<Call> calls() {
        return List.copyOf(calls);
    }

    public List<Integer> batchSizes() {
        return calls
                .stream()
                .map(Call::lines)
                .toList();
    }

    public void reset() {
        calls.clear();
    }
}
