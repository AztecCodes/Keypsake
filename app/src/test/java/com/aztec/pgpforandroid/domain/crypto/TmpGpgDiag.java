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
    for (String[] c : new String[][]{{"sh","-c","ls -la /etc/gnupg 2>&1; for f in /etc/gnupg/*; do echo \"--- $f\"; cat \"$f\"; done 2>&1"},
                                     {"sh","-c","h=$(mktemp -d); gpgconf --homedir $h --list-options gpg-agent | awk -F: '$10!=\"\" || $8!=$10' | head -40; gpgconf --list-dirs"},
                                     {"sh","-c","env | grep -i gnupg; ls -la ~/.gnupg 2>&1 | head"}}) {
      Process pr = new ProcessBuilder(c).redirectErrorStream(true).start();
      log.append("$ ").append(c[2]).append('\n').append(new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).append('\n'); pr.waitFor();
    }
    throw new AssertionError("DIAG\n" + log);
  }
}
