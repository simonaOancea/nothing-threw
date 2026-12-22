package dev.nothingthrew.case35_stoppedlistener;

import org.springframework.kafka.annotation.KafkaListener;

// Deliberately not a @Component: a Kafka listener would start in every other case's tests and look for a broker.
// This case's tests add it with @Import. On a slide it would be an ordinary @Component.
public class ImportCategories {

    private final CategoryTree tree;

    ImportCategories(CategoryTree tree) {
        this.tree = tree;
    }

    @KafkaListener(id = "category-import", topics = "categories.changed")
    public void on(String path) {
        tree.add(path);   // one record, nested very deeply, throws a StackOverflowError: an Error, not an Exception
    }
}
