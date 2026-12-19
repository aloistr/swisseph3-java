package ch.astro.swisseph3.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * The output of ChartExample without arguments must equal chart_example.txt,
 * the reference output of chart_example of the other Swiss Ephemeris 3
 * bindings (copy of seswiftdev Tests/ChartExampleTests/chart_example.txt,
 * identical to sedartdev test/data/chart_example.txt, md5 e5244435...).
 */
class ChartExampleTest {
  @Test
  void sameOutputAsOtherBindings() throws Exception {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    PrintWriter out = new PrintWriter(new OutputStreamWriter(bytes, StandardCharsets.UTF_8));
    ChartExample.run(new String[0], out);
    String got = new String(bytes.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n");
    String expected;
    try (InputStream in = ChartExampleTest.class.getResourceAsStream("/chart_example.txt")) {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      int n;
      while ((n = in.read(buf)) > 0) {
        b.write(buf, 0, n);
      }
      // git on Windows may check the file out with CRLF line ends
      expected = new String(b.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
    assertEquals(expected, got);
  }
}
