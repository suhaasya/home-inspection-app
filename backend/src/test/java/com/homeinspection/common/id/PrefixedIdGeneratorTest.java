package com.homeinspection.common.id;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PrefixedIdGeneratorTest {

    private final PrefixedIdGenerator generator = new PrefixedIdGenerator();

    @Test
    void generatesPrefixedMonotonicUlids() {
        String first = generator.generate(IdPrefix.INS);
        String second = generator.generate(IdPrefix.INS);

        assertThat(first).startsWith("ins_").hasSize(30);
        assertThat(second).startsWith("ins_").hasSize(30);
        assertThat(second).isGreaterThan(first);
    }
}
