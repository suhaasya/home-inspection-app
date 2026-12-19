package com.homeinspection.common.id;

import com.github.f4b6a3.ulid.UlidCreator;
import org.springframework.stereotype.Component;

@Component
public class PrefixedIdGenerator {

    public String generate(IdPrefix prefix) {
        return prefix.value() + "_" + UlidCreator.getMonotonicUlid().toString();
    }
}
