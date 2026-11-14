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
import java.util.Set;
import org.zeroturnaround.exec.ProcessExecutor;

/**
 * Root CLI entrypoint to manage Spring Boot deployment on AWS ECS Fargate.
 */
class DeployBackend {

    private static final Set<String> DEPLOY_ACTIONS = Set.of("deploy", "up");
    private static final Set<String> PROVISION_ACTIONS = Set.of("provision", "infra");
    private static final Set<String> DESTROY_ACTIONS = Set.of("destroy", "down");
    private static final Set<String> MANAGE_ACTIONS = Set.of(
        "pause", "stop", "resume", "start", "status", "info", "logs"
    );

    public static void main(String... args) {
        Path rootDir = findRootDir();
        Path scriptsDir = rootDir.resolve("server").resolve("scripts");

        String action = args.length > 0 ? args[0] : "deploy";

        Path scriptToRun;
        List<String> passArgs = new ArrayList<>();

        if (DEPLOY_ACTIONS.contains(action)) {
            scriptToRun = scriptsDir.resolve("deploy_backend.py");
            if (args.length > 1) {
                passArgs.addAll(Arrays.asList(args).subList(1, args.length));
            }
        } else if (PROVISION_ACTIONS.contains(action)) {
            scriptToRun = scriptsDir.resolve("provision_ecs.py");
            if (args.length > 1) {
                passArgs.addAll(Arrays.asList(args).subList(1, args.length));
            }
        } else if ("build".equals(action)) {
            scriptToRun = scriptsDir.resolve("build_image.py");
            if (args.length > 1) {
                passArgs.addAll(Arrays.asList(args).subList(1, args.length));
            }
        } else if (DESTROY_ACTIONS.contains(action)) {
            scriptToRun = scriptsDir.resolve("destroy_ecs.py");
            if (args.length > 1) {
                passArgs.addAll(Arrays.asList(args).subList(1, args.length));
            }
        } else if (MANAGE_ACTIONS.contains(action)) {
            scriptToRun = scriptsDir.resolve("manage_ecs.py");
            passArgs.addAll(Arrays.asList(args));
        } else {
            printUsage();
            System.exit(1);
            return;
        }

        String python = findPythonExecutable();
        List<String> command = new ArrayList<>();
        command.add(python);
        command.add(scriptToRun.toString());
        command.addAll(passArgs);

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
        System.out.println("Usage: ./deploy-backend.java [deploy|provision|build|pause|stop|resume|start|status|logs|destroy]");
        System.out.println("");
        System.out.println("Commands:");
        System.out.println("  deploy         - Full deploy: build Docker image, push to ECR, update ECS (default)");
        System.out.println("  provision      - Provision ALB, ECS cluster, and ECR via CloudFormation");
        System.out.println("  build          - Build & push Docker image only (local Docker or AWS CodeBuild)");
        System.out.println("  pause / stop   - Scale tasks to 0 (pauses Fargate compute charges)");
        System.out.println("  resume / start - Resume task to 1 (wakes up backend)");
        System.out.println("  status         - View ALB URL, health status, and running tasks");
        System.out.println("  logs           - Tail CloudWatch logs from the running Spring Boot container");
        System.out.println("  destroy        - Delete ECS service, cluster, ALB, and stack completely ($0 cost)");
    }

    private static Path findRootDir() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.isDirectory(current.resolve("server").resolve("scripts"))) {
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
