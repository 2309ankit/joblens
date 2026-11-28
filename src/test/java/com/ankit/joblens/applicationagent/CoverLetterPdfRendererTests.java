package com.ankit.joblens.applicationagent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.List;
import org.apache.tika.Tika;
import org.junit.jupiter.api.Test;

class CoverLetterPdfRendererTests {

  @Test
  void rendersAOnePagePdfThatCanBeParsedBack() throws Exception {
    GeneratedCoverLetter draft =
        new GeneratedCoverLetter(
            "Backend Engineer",
            "Example Labs",
            "Application for Backend Engineer",
            List.of(
                new GeneratedCoverLetter.Paragraph(
                    "I am applying for the Backend Engineer role and bring confirmed Java skills for the reliable services described by the team.",
                    List.of("Backend Engineer", "Java"),
                    List.of("reliable services")),
                new GeneratedCoverLetter.Paragraph(
                    "My confirmed background aligns with the requested backend work, and I welcome a discussion about supporting the stated customer workflows.",
                    List.of("Backend Engineer"),
                    List.of("customer workflows"))),
            "nvidia/test-model",
            "application-cover-letter-v1",
            100,
            50);

    byte[] pdf = new CoverLetterPdfRenderer().renderAndVerify(draft);

    assertThat(new String(pdf, 0, 8, java.nio.charset.StandardCharsets.ISO_8859_1))
        .isEqualTo("%PDF-1.4");
    assertThat(new Tika().parseToString(new ByteArrayInputStream(pdf)))
        .contains("Application for Backend Engineer", "Dear Hiring Team", "Sincerely");
  }
}
