package com.workhour.ui.export;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvExportSupportTest {
    @Test
    void csvEscapesCommasQuotesAndLineBreaks() {
        assertEquals("\"a,b\"", CsvExportSupport.csv("a,b"));
        assertEquals("\"a\"\"b\"", CsvExportSupport.csv("a\"b"));
        assertEquals("\"a\nb\"", CsvExportSupport.csv("a\nb"));
    }
}
