///usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS org.zeroturnaround:zt-exec:1.12
//DEPS org.slf4j:slf4j-nop:1.7.36
//JAVA 17+

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.zeroturnaround.exec.ProcessExecutor;

/**
 * Root CLI entrypoint to manage React Client S3 & CloudFront deployment.
 */
class DeployClient {

    public static void main(String... args) {
        Path rootDir = findRootDir();
        Path scriptsDir = rootDir.resolve("client").resolve("scripts");

        String action = args.length > 0 ? args[0] : "deploy";

        Map<String, Path> actionMap = Map.ofEntries(
            Map.entry("infra", scriptsDir.resolve("provision_infra.py")),
            Map.entry("provision", scriptsDir.resolve("provision_infra.py")),
            Map.entry("deploy", scriptsDir.resolve("deploy_s3.py")),
            Map.entry("build-and-deploy", scriptsDir.resolve("deploy_s3.py")),
            Map.entry("status", scriptsDir.resolve("status_client.py")),
            Map.entry("info", scriptsDir.resolve("status_client.py")),
            Map.entry("destroy", scriptsDir.resolve("destroy_infra.py")),
            Map.entry("down", scriptsDir.resolve("destroy_infra.py")),
            Map.entry("domain", scriptsDir.resolve("attach_custom_domain.py")),
            Map.entry("cert", scriptsDir.resolve("attach_custom_domain.py"))
        );

        if (!actionMap.containsKey(action)) {
            printUsage();
            System.exit(1);
        }

        Path scriptToRun = actionMap.get(action);
        String python = findPythonExecutable();

        List<String> command = new ArrayList<>();
        command.add(python);
        command.add(scriptToRun.toString());
        if (args.length > 1) {
            command.addAll(Arrays.asList(args).subList(1, args.length));
        }

        try {
            int exitCode = new ProcessExecutor()
                .command(command)
                .directory(rootDir.toFile())
                .redirectInput(System.in)
                .redirectOutput(System.out)
                .redirectError(System.err)
                .exitValueAny()
                .execute()
                .getExitValue();
            System.exit(exitCode);
        } catch (Exception e) {
            System.err.println("Execution failed: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.out.println("Usage: ./deploy-client.java [infra|deploy|status|domain|destroy]");
        System.out.println("");
        System.out.println("Commands:");
        System.out.println("  infra    - Provision S3 & CloudFront via CloudFormation");
        System.out.println("  deploy   - Build and deploy React client to S3 & invalidate CloudFront (default)");
        System.out.println("  status   - View S3 bucket, CloudFront domain, invalidation status, and live URL");
        System.out.println("  domain   - Configure custom domain & SSL certificate on AWS CloudFront");
        System.out.println("  destroy  - Empty S3 bucket and delete CloudFormation stack (zero-cost teardown)");
    }

    private static Path findRootDir() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.isDirectory(current.resolve("client").resolve("scripts"))) {
                return current;
            }
            current = current.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    private static String findPythonExecutable() {
        String envPython = System.getenv("PYTHON");
        if (envPython != null && !envPython.isBlank() && new File(envPython).canExecute()) {
            return envPython;
        }
        for (String cmd : List.of("python3", "python")) {
            try {
                int exit = new ProcessExecutor()
                    .command(cmd, "--version")
                    .exitValueAny()
                    .execute()
                    .getExitValue();
                if (exit == 0) {
                    return cmd;
                }
            } catch (Exception ignored) {
            }
        }
        return "python3";
    }
}
