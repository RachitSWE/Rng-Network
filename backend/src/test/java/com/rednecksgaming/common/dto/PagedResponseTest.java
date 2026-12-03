// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.common.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PagedResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("from(Page) preserves all 8 pagination fields matching frontend PageData<T>")
    void fromPage_preservesAllMetadataAndJsonShape() throws Exception {
        Page<String> springPage = new PageImpl<>(
                List.of("alpha", "beta"),
                PageRequest.of(1, 2),
                5
        );

        PagedResponse<String> response = PagedResponse.from(springPage);
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(response));

        assertThat(json.get("content")).hasSize(2);
        assertThat(json.get("content").get(0).asText()).isEqualTo("alpha");
        assertThat(json.get("totalElements").asLong()).isEqualTo(5L);
        assertThat(json.get("totalPages").asInt()).isEqualTo(3);
        assertThat(json.get("size").asInt()).isEqualTo(2);
        assertThat(json.get("number").asInt()).isEqualTo(1);
        assertThat(json.get("first").asBoolean()).isFalse();
        assertThat(json.get("last").asBoolean()).isFalse();
        assertThat(json.get("empty").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("from(Page) handles empty first/last page accurately")
    void fromEmptyPage_setsEmptyAndBoundaryFlags() {
        Page<String> emptyPage = Page.empty(PageRequest.of(0, 20));
        PagedResponse<String> response = PagedResponse.from(emptyPage);

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.number()).isZero();
        assertThat(response.first()).isTrue();
        assertThat(response.last()).isTrue();
        assertThat(response.empty()).isTrue();
    }
}
