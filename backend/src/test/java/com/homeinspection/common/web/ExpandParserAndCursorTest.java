package com.homeinspection.common.web;

import com.homeinspection.common.error.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpandParserAndCursorTest {

    @Test
    void parsesExpandBracketAndPlainParameters() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("expand[]", "inspector");
        request.addParameter("expand", "sections");

        Set<String> expanded = ExpandParser.parse(request, Set.of("inspector", "sections"));

        assertThat(expanded).containsExactly("inspector", "sections");
    }

    @Test
    void rejectsUnknownExpandPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("expand[]", "unknown_field");

        assertThatThrownBy(() -> ExpandParser.parse(request, Set.of("inspector")))
                .isInstanceOf(ApiException.class)
                .extracting("code", "param")
                .containsExactly("expand_invalid", "expand");
    }

    @Test
    void validatesCursorPageRequestBoundsAndMutualExclusion() {
        CursorPageRequest defaults = CursorPageRequest.of(null, "ins_01", null);
        assertThat(defaults.limit()).isEqualTo(20);
        assertThat(defaults.startingAfter()).isEqualTo("ins_01");

        assertThatThrownBy(() -> CursorPageRequest.of(101, null, null))
                .isInstanceOf(ApiException.class)
                .extracting("code", "param")
                .containsExactly("parameter_invalid", "limit");

        assertThatThrownBy(() -> CursorPageRequest.of(20, "ins_01", "ins_02"))
                .isInstanceOf(ApiException.class)
                .extracting("code", "param")
                .containsExactly("parameter_invalid", "starting_after");
    }
}
