package school_management_system.com.school_management_system.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.common.export.Csv;

class CsvTest {

    @Test
    void quotesSeparatorsAndDisarmsFormulasButKeepsNegativeNumbers() {
        String csv = new String(new Csv("a", "b", "c", "d")
                .row("=1+1", "say \"hi\", ok", new BigDecimal("-5.00"), null)
                .row("@cmd", "+855", "-text", "line\nbreak")
                .toBytes(), StandardCharsets.UTF_8);

        assertThat(csv).isEqualTo("﻿a,b,c,d\r\n"
                + "'=1+1,\"say \"\"hi\"\", ok\",-5.00,\r\n"
                + "'@cmd,'+855,'-text,\"line\nbreak\"\r\n");
    }
}
