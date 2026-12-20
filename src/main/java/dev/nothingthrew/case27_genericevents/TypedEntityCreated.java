package dev.nothingthrew.case27_genericevents;

import org.springframework.core.ResolvableType;
import org.springframework.core.ResolvableTypeProvider;

// The same event, telling Spring at runtime which type it carries.
public record TypedEntityCreated<T>(T entity) implements ResolvableTypeProvider {

    @Override
    public ResolvableType getResolvableType() {
        return ResolvableType.forClassWithGenerics(getClass(), ResolvableType.forInstance(entity));
    }
}
