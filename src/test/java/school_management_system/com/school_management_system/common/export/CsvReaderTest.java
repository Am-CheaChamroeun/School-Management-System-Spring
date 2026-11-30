package school_management_system.com.school_management_system.common.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import school_management_system.com.school_management_system.common.exception.ApiException;

class CsvReaderTest {

    @Test
    void readsQuotedCellsWithCommasQuotesAndLineBreaks() {
        assertThat(read("a,b,c\r\n\"x,y\",\"say \"\"hi\"\"\",\"two\nlines\"\r\n"))
                .containsExactly(List.of("a", "b", "c"), List.of("x,y", "say \"hi\"", "two\nlines"));
    }

    @Test
    void acceptsAByteOrderMarkPlainNewlinesAndNoFinalNewline() {
        assertThat(read("﻿a,b\n1,\n,\"\""))
                .containsExactly(List.of("a", "b"), List.of("1", ""), List.of("", ""));
    }

    @Test
    void readsBackWhatTheWriterProduced() {
        byte[] written = new Csv("name", "phone", "note")
                .row("=SUM(A1)", "+855 12 345", "'quoted' text, \"here\"")
                .toBytes();

        assertThat(CsvReader.read(written).get(1))
                .containsExactly("=SUM(A1)", "+855 12 345", "'quoted' text, \"here\"");
    }

    @ParameterizedTest
    @ValueSource(strings = { "a,\"never closed", "a,\"b\"c", "a,b\"c\"" })
    void rejectsMalformedText(String text) {
        assertThatThrownBy(() -> read(text)).isInstanceOf(ApiException.class).hasMessageContaining("row 1");
    }

    @Test
    void rejectsFilesThatAreNotUtf8Text() {
        assertThatThrownBy(() -> CsvReader.read(new byte[] { 'a', (byte) 0xE9, ',' }))
                .isInstanceOf(ApiException.class).hasMessageContaining("UTF-8");
        assertThatThrownBy(() -> read("a\0b")).isInstanceOf(ApiException.class);
    }

    private static List<List<String>> read(String text) {
        return CsvReader.read(text.getBytes(StandardCharsets.UTF_8));
    }
}
