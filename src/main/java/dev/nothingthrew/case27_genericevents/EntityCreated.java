package dev.nothingthrew.case27_genericevents;

// One event class for every kind of entity. The type parameter says which.
public record EntityCreated<T>(T entity) {
}
