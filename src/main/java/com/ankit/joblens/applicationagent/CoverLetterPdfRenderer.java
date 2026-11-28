package com.ankit.joblens.applicationagent;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.tika.Tika;

public class CoverLetterPdfRenderer {
  private static final int MAX_LINES = 46;
  private final Tika tika = new Tika();

  public byte[] renderAndVerify(GeneratedCoverLetter draft) {
    byte[] pdf = render(draft);
    try {
      String extracted = tika.parseToString(new ByteArrayInputStream(pdf));
      String expected = draft.paragraphs().getFirst().text().substring(0, 40);
      if (!extracted.contains(draft.subject()) || !extracted.contains(expected)) {
        throw failure("Generated PDF did not preserve the expected cover-letter text", null);
      }
      return pdf;
    } catch (ApplicationAgentException exception) {
      throw exception;
    } catch (Exception exception) {
      throw failure("Generated PDF could not be verified", exception);
    }
  }

  private static byte[] render(GeneratedCoverLetter draft) {
    List<String> lines = new ArrayList<>();
    lines.addAll(wrap(draft.subject(), 80));
    lines.add("");
    lines.add("Dear Hiring Team,");
    lines.add("");
    for (GeneratedCoverLetter.Paragraph paragraph : draft.paragraphs()) {
      lines.addAll(wrap(paragraph.text(), 86));
      lines.add("");
    }
    lines.add("Sincerely,");
    if (lines.size() > MAX_LINES) {
      throw failure("Generated cover letter is too long for the verified one-page PDF", null);
    }
    StringBuilder content = new StringBuilder("BT\n/F1 11 Tf\n14 TL\n72 770 Td\n");
    for (String line : lines) {
      content.append('(').append(pdfLiteral(line)).append(") Tj\nT*\n");
    }
    content.append("ET\n");
    byte[] stream = content.toString().getBytes(StandardCharsets.ISO_8859_1);
    List<byte[]> objects =
        List.of(
            bytes("<< /Type /Catalog /Pages 2 0 R >>"),
            bytes("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"),
            bytes(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>"),
            bytes(
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"),
            concatenate(
                bytes("<< /Length " + stream.length + " >>\nstream\n"),
                stream,
                bytes("endstream")));
    try {
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      output.write(bytes("%PDF-1.4\n%JobLens\n"));
      List<Integer> offsets = new ArrayList<>();
      for (int index = 0; index < objects.size(); index++) {
        offsets.add(output.size());
        output.write(bytes((index + 1) + " 0 obj\n"));
        output.write(objects.get(index));
        output.write(bytes("\nendobj\n"));
      }
      int xref = output.size();
      output.write(bytes("xref\n0 " + (objects.size() + 1) + "\n"));
      output.write(bytes("0000000000 65535 f \n"));
      for (Integer offset : offsets) {
        output.write(bytes(String.format("%010d 00000 n \n", offset)));
      }
      output.write(
          bytes(
              "trailer\n<< /Size "
                  + (objects.size() + 1)
                  + " /Root 1 0 R >>\nstartxref\n"
                  + xref
                  + "\n%%EOF\n"));
      return output.toByteArray();
    } catch (IOException exception) {
      throw failure("Generated PDF could not be assembled", exception);
    }
  }

  private static List<String> wrap(String text, int width) {
    List<String> lines = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String word : text.replaceAll("\\s+", " ").strip().split(" ")) {
      if (line.length() > 0 && line.length() + word.length() + 1 > width) {
        lines.add(line.toString());
        line.setLength(0);
      }
      if (line.length() > 0) {
        line.append(' ');
      }
      line.append(word);
    }
    if (!line.isEmpty()) {
      lines.add(line.toString());
    }
    return lines;
  }

  private static String pdfLiteral(String value) {
    StringBuilder result = new StringBuilder();
    for (char character : value.toCharArray()) {
      char safe = character >= 32 && character <= 255 ? character : '?';
      if (safe == '\\' || safe == '(' || safe == ')') {
        result.append('\\');
      }
      result.append(safe);
    }
    return result.toString();
  }

  private static byte[] bytes(String value) {
    return value.getBytes(StandardCharsets.ISO_8859_1);
  }

  private static byte[] concatenate(byte[]... values) {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    try {
      for (byte[] value : values) {
        output.write(value);
      }
      return output.toByteArray();
    } catch (IOException exception) {
      throw failure("Generated PDF could not be assembled", exception);
    }
  }

  private static ApplicationAgentException failure(String message, Throwable cause) {
    return new ApplicationAgentException(
        ApplicationAgentException.Reason.PROVIDER_FAILURE, message, cause);
  }
}
