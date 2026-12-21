package com.seanfulton.MythKeeper.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ErrorReportTest {

    @Test
    void aServerError_saysWhere_butNeverWhatItsMessagesSay() {
        Exception error = new IllegalStateException("outer secret", new NullPointerException("the note says: secret plan"));
        ErrorReport report = ErrorReport.ofServer(error, "GET /api/v1/x/{id}");
        assertThat(report.title()).isEqualTo("NullPointerException in ErrorReportTest.aServerError_saysWhere_butNeverWhatItsMessagesSay");
        assertThat(report.detail()).contains("java.lang.IllegalStateException", "Caused by java.lang.NullPointerException", "ErrorReportTest.")
                .doesNotContain("secret");
    }

    @Test
    void theSameError_isOneKind_andAnotherPlaceAnother() {
        assertThat(fail("a").fingerprint()).isEqualTo(fail("a").fingerprint()).isNotEqualTo(fail("b").fingerprint());
    }

    private static ErrorReport fail(String place) {
        return ErrorReport.ofServer(new IllegalStateException(), place);
    }

    @Test
    void aBrowserError_keepsNamesInTheCode_andDropsOtherQuotes() {
        String stack = "TypeError: secret\n    at Sheet (https://table.example/assets/index-a1.js?v=9:10:20)\nmy secret note\nrender@http://localhost:5173/src/App.tsx:3:4";
        ErrorReport report = ErrorReport.ofBrowser("TypeError", "Cannot read 'title' of \"the secret plan\"", stack, "/c/…/live");
        assertThat(report.title()).isEqualTo("TypeError: Cannot read 'title' of \"…\"");
        assertThat(report.detail()).isEqualTo("at Sheet (/assets/index-a1.js:10:20)\nrender@/src/App.tsx:3:4");
        assertThat(report.place()).isEqualTo("/c/…/live");
    }

    @Test
    void whatABrowserMakesUp_isNotKept() {
        ErrorReport report = ErrorReport.ofBrowser("<b>x</b>", null, "nonsense", "/c/abc123/my-campaign");
        assertThat(report.title()).isEqualTo("Error");
        assertThat(report.detail()).isEmpty();
        assertThat(report.place()).isEqualTo("unknown page");
        assertThat(ErrorReport.ofBrowser("SyntaxError", "Unexpected token h, hello is not valid JSON", null, "/").title()).isEqualTo("SyntaxError");
    }
}
