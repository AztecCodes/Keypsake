package com.aztec.pgpforandroid.domain.crypto;
import com.aztec.pgpforandroid.data.keyring.KeyRepository;
import com.aztec.pgpforandroid.domain.model.KeyType;
import org.bouncycastle.bcpg.*; import org.bouncycastle.openpgp.*; import org.bouncycastle.openpgp.operator.*; import org.bouncycastle.openpgp.operator.bc.*;
import org.junit.Test; import java.io.*; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*;
public class TmpGpgDiag {
  StringBuilder log = new StringBuilder();
  String run(File home, byte[] in, String... a) throws Exception {
    List<String> c = new ArrayList<>(Arrays.asList("gpg","--homedir",home.getPath(),"--batch","--yes","--pinentry-mode","loopback"));
    c.addAll(Arrays.asList(a));
    Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
    if (in != null) p.getOutputStream().write(in); p.getOutputStream().close();
    String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8); int rc = p.waitFor();
    log.append("  gpg ").append(a[a.length-1]).append(" -> ").append(rc).append(rc != 0 ? " " + out.replace('\n', '|') : "").append('\n');
    return out;
  }
  String agentConf = null;
  File home() throws Exception {
    File h = Files.createTempDirectory(new File("/tmp").toPath(), "d").toFile();
    if (agentConf != null) Files.write(new File(h, "gpg-agent.conf").toPath(), ("log-file " + h + "/agent.log\n" + agentConf).getBytes());
    return h;
  }
  interface Enc { PBESecretKeyEncryptor get() throws Exception; }
  static PGPSecretKeyRing reprotect(PGPSecretKeyRing r, char[] old, Enc e) throws Exception {
    List<PGPSecretKey> keys = new ArrayList<>();
    PBESecretKeyDecryptor dec = new BcPBESecretKeyDecryptorBuilder(new BcPGPDigestCalculatorProvider()).build(old);
    for (PGPSecretKey k : r) keys.add(PGPSecretKey.copyWithNewPassword(k, dec, e == null ? null : e.get()));
    return new PGPSecretKeyRing(keys);
  }
  static Enc enc(int cipher, int hash, int count) { return () -> new BcPBESecretKeyEncryptorBuilder(cipher, new BcPGPDigestCalculatorProvider().get(hash), count).build("pw".toCharArray()); }
  void variant(String name, PGPSecretKeyRing ring, boolean protectedKey) throws Exception {
    log.append("== ").append(name).append('\n');
    KeyRepository repo = new KeyRepository(Files.createTempDirectory("w").toFile()); PgpService ops = new PgpService(repo);
    String fp = repo.addKeyPair(ring);
    File h = home();
    List<String> imp = new ArrayList<>(); if (protectedKey) { imp.add("--passphrase"); imp.add("pw"); } imp.add("--import");
    run(h, repo.exportSecretArmored(fp).getBytes(StandardCharsets.US_ASCII), imp.toArray(new String[0]));
    String msg = ops.encryptText("hello", Collections.singletonList(fp), null);
    run(h, msg.getBytes(StandardCharsets.US_ASCII), "--passphrase", "pw", "--decrypt");
    run(h, msg.getBytes(StandardCharsets.US_ASCII), "--passphrase", "pw", "--decrypt");
    new ProcessBuilder("gpgconf", "--homedir", h.getPath(), "--kill", "gpg-agent").start().waitFor();
    File log2 = new File(h, "agent.log");
    if (log2.exists()) for (String l : Files.readAllLines(log2.toPath()))
      if (l.matches(".*(rror|failed|Bad|testkey .*=>|unprotect|convert).*") && l.length() < 300) log.append("    agent: ").append(l.replaceAll("^\\S+ \\S+ ", "")).append('\n');
  }
  @Test public void diag() throws Exception {
    char[] p = "pw".toCharArray();
    PGPSecretKeyRing r = new KeyGenerator().generate("A <a@example.org>", p, KeyType.ED25519, 0);
    for (int i = 0; i < 2; i++) {
      log.append("== no conf #" + i + "\n");
      KeyRepository repo = new KeyRepository(Files.createTempDirectory("w").toFile()); PgpService ops = new PgpService(repo);
      String fp = repo.addKeyPair(r);
      File h = home();
      run(h, repo.exportSecretArmored(fp).getBytes(StandardCharsets.US_ASCII), "--passphrase", "pw", "--import");
      dumpKeys(h, "after import");
      String msg = ops.encryptText("hello", Collections.singletonList(fp), null);
      run(h, msg.getBytes(StandardCharsets.US_ASCII), "--passphrase", "pw", "--decrypt");
      dumpKeys(h, "after decrypt");
      Process ls = new ProcessBuilder("sh", "-c", "pid=$(pgrep -n gpg-agent); ls -l /proc/$pid/fd 2>&1 | head -12").redirectErrorStream(true).start();
      log.append("  agent fds:\n").append(new String(ls.getInputStream().readAllBytes(), StandardCharsets.UTF_8)); ls.waitFor();
    }
    throw new AssertionError("DIAG\n" + log);
  }
  void dumpKeys(File h, String when) throws Exception {
    File[] keys = new File(h, "private-keys-v1.d").listFiles();
    log.append("  key files ").append(when).append(":\n");
    if (keys != null) for (File k : keys) {
      byte[] b = Files.readAllBytes(k.toPath());
      String t = new String(b, StandardCharsets.ISO_8859_1).replaceAll("[^\\x20-\\x7e]", ".");
      log.append("    ").append(k.getName()).append(" ").append(b.length).append(" bytes: ").append(t, 0, Math.min(160, t.length())).append('\n');
      int i = t.indexOf("gpg-agent"); if (i >= 0) log.append("      CONTAINS LOG TEXT: ").append(t, Math.max(0, i - 20), Math.min(t.length(), i + 120)).append('\n');
    }
  }
}
