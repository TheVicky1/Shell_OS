import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        
        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();
            
            if (input.isEmpty()) continue;

            // Check if there's a pipeline operator '|' outside of quotes
            if (hasUnquotedPipe(input)) {
                handlePipeline(input);
                continue;
            }
            
            // Standard execution logic for single commands
            executeSingleCommand(input);
        }
    }

    private static boolean hasUnquotedPipe(String input) {
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
            } else if (c == '\\' && !inSingleQuotes && !inDoubleQuotes) {
                i++; // Skip next escaped character
            } else if (c == '|' && !inSingleQuotes && !inDoubleQuotes) {
                return true;
            }
        }
        return false;
    }

    private static void handlePipeline(String input) throws Exception {
        // Split the raw string into left and right sides by the unquoted '|'
        int pipeIdx = -1;
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '\'' && !inDoubleQuotes) inSingleQuotes = !inSingleQuotes;
            else if (c == '"' && !inSingleQuotes) inDoubleQuotes = !inDoubleQuotes;
            else if (c == '\\' && !inSingleQuotes && !inDoubleQuotes) i++;
            else if (c == '|' && !inSingleQuotes && !inDoubleQuotes) {
                pipeIdx = i;
                break;
            }
        }

        String leftRaw = input.substring(0, pipeIdx).trim();
        String rightRaw = input.substring(pipeIdx + 1).trim();

        List<String> leftArgs = parseInput(leftRaw);
        List<String> rightArgs = parseInput(rightRaw);

        if (leftArgs.isEmpty() || rightArgs.isEmpty()) return;

        String leftCmd = leftArgs.get(0);
        String rightCmd = rightArgs.get(0);

        String leftPath = getPath(leftCmd);
        String rightPath = getPath(rightCmd);

        if (leftPath == null) {
            System.err.println(leftCmd + ": command not found");
            return;
        }
        if (rightPath == null) {
            System.err.println(rightCmd + ": command not found");
            return;
        }

        // Initialize both processes
        ProcessBuilder pbLeft = new ProcessBuilder(leftArgs);
        pbLeft.directory(new File(System.getProperty("user.dir")));
        pbLeft.redirectInput(ProcessBuilder.Redirect.INHERIT);
        pbLeft.redirectOutput(ProcessBuilder.Redirect.PIPE); // Pipe stdout out
        pbLeft.redirectError(ProcessBuilder.Redirect.INHERIT);

        ProcessBuilder pbRight = new ProcessBuilder(rightArgs);
        pbRight.directory(new File(System.getProperty("user.dir")));
        pbRight.redirectInput(ProcessBuilder.Redirect.PIPE); // Accept piped stdin
        pbRight.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        pbRight.redirectError(ProcessBuilder.Redirect.INHERIT);

        Process pLeft = pbLeft.start();
        Process pRight = pbRight.start();

        // Relay output from left process stream directly to right process stream
        try (InputStream leftOut = pLeft.getInputStream();
             OutputStream rightIn = pRight.getOutputStream()) {
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = leftOut.read(buffer)) != -1) {
                rightIn.write(buffer, 0, bytesRead);
                rightIn.flush();
            }
        } catch (Exception e) {
            // Ignore pipeline breaks
        }

        pLeft.waitFor();
        pRight.waitFor();
    }

    private static void executeSingleCommand(String input) throws Exception {
        List<String> parsedArgs = parseInput(input);
        if (parsedArgs.isEmpty()) return;
        
        String stdoutFile = null;
        String stderrFile = null;
        boolean isAppendStdout = false; 
        boolean isAppendStderr = false; 
        
        for (int i = 0; i < parsedArgs.size(); i++) {
            String arg = parsedArgs.get(i);
            if (arg.equals(">>") || arg.equals("1>>")) {
                if (i + 1 < parsedArgs.size()) {
                    stdoutFile = parsedArgs.get(i + 1);
                    isAppendStdout = true;
                    parsedArgs.remove(i + 1);
                    parsedArgs.remove(i);
                    i--; 
                }
            } else if (arg.equals(">") || arg.equals("1>")) {
                if (i + 1 < parsedArgs.size()) {
                    stdoutFile = parsedArgs.get(i + 1);
                    isAppendStdout = false;
                    parsedArgs.remove(i + 1);
                    parsedArgs.remove(i);
                    i--; 
                }
            } else if (arg.equals("2>>")) {
                if (i + 1 < parsedArgs.size()) {
                    stderrFile = parsedArgs.get(i + 1);
                    isAppendStderr = true;
                    parsedArgs.remove(i + 1);
                    parsedArgs.remove(i);
                    i--; 
                }
            } else if (arg.equals("2>")) {
                if (i + 1 < parsedArgs.size()) {
                    stderrFile = parsedArgs.get(i + 1);
                    isAppendStderr = false;
                    parsedArgs.remove(i + 1);
                    parsedArgs.remove(i);
                    i--; 
                }
            }
        }
        
        if (parsedArgs.isEmpty()) return;

        if (stdoutFile != null) {
            File f = new File(stdoutFile);
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            if (!isAppendStdout) {
                Files.writeString(f.toPath(), "");
            } else if (!f.exists()) {
                f.createNewFile();
            }
        }
        if (stderrFile != null) {
            File f = new File(stderrFile);
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            if (!isAppendStderr) {
                Files.writeString(f.toPath(), "");
            } else if (!f.exists()) {
                f.createNewFile();
            }
        }

        String cmd = parsedArgs.get(0);
        
        if (cmd.equals("exit")) {
            System.exit(0);
        } else if (cmd.equals("echo")) {
            String out = String.join(" ", parsedArgs.subList(1, parsedArgs.size()));
            writeOutput(out, stdoutFile, isAppendStdout);
        } else if (cmd.equals("pwd")) {
            writeOutput(System.getProperty("user.dir"), stdoutFile, isAppendStdout);
        } else if (cmd.equals("cd")) {
            String dir = parsedArgs.size() > 1 ? parsedArgs.get(1) : "~";
            if (dir.equals("~")) {
                String homeDir = System.getenv("HOME");
                if (homeDir != null) System.setProperty("user.dir", homeDir);
            } else {
                Path currentPath = Paths.get(System.getProperty("user.dir"));
                Path newPath = currentPath.resolve(dir).normalize();
                if (Files.isDirectory(newPath)) {
                    System.setProperty("user.dir", newPath.toString());
                } else {
                    writeError("cd: " + dir + ": No such file or directory", stderrFile, isAppendStderr);
                }
            }
        } else if (cmd.equals("type")) {
            if (parsedArgs.size() < 2) return;
            String target = parsedArgs.get(1);
            
            if (target.equals("echo") || target.equals("exit") || target.equals("type") || target.equals("pwd") || target.equals("cd")) {
                writeOutput(target + " is a shell builtin", stdoutFile, isAppendStdout);
            } else {
                String path = getPath(target);
                if (path != null) {
                    writeOutput(target + " is " + path, stdoutFile, isAppendStdout);
                } else {
                    writeError(target + ": not found", stderrFile, isAppendStderr);
                }
            }
        } else {
            String path = getPath(cmd);
            if (path != null) {
                try {
                    ProcessBuilder pb = new ProcessBuilder(parsedArgs);
                    pb.directory(new File(System.getProperty("user.dir")));
                    
                    if (stdoutFile != null) {
                        File f = new File(stdoutFile);
                        if (isAppendStdout) pb.redirectOutput(ProcessBuilder.Redirect.appendTo(f));
                        else pb.redirectOutput(f);
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    
                    if (stderrFile != null) {
                        File f = new File(stderrFile);
                        if (isAppendStderr) pb.redirectError(ProcessBuilder.Redirect.appendTo(f));
                        else pb.redirectError(f);
                    } else {
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    
                    Process process = pb.start();
                    process.waitFor();
                } catch (Exception e) {
                    writeError(cmd + ": command not found", stderrFile, isAppendStderr);
                }
            } else {
                writeError(cmd + ": command not found", stderrFile, isAppendStderr);
            }
        }
    }

    private static void writeOutput(String output, String redirectFile, boolean append) {
        if (redirectFile != null) {
            try {
                File f = new File(redirectFile);
                if (append) {
                    Files.writeString(f.toPath(), output + "\n", StandardOpenOption.APPEND);
                } else {
                    Files.writeString(f.toPath(), output + "\n");
                }
            } catch (Exception e) {
                System.out.println("Error writing to file");
            }
        } else {
            System.out.println(output);
        }
    }

    private static void writeError(String errorMsg, String redirectFile, boolean append) {
        if (redirectFile != null) {
            try {
                File f = new File(redirectFile);
                if (append) {
                    Files.writeString(f.toPath(), errorMsg + "\n", StandardOpenOption.APPEND);
                } else {
                    Files.writeString(f.toPath(), errorMsg + "\n");
                }
            } catch (Exception e) {
                System.out.println("Error writing to file");
            }
        } else {
            System.err.println(errorMsg);
        }
    }

    private static List<String> parseInput(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean inArg = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                inArg = true; 
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                inArg = true;
            } else if (c == '\\') {
                if (inSingleQuotes) {
                    currentArg.append(c);
                } else if (inDoubleQuotes) {
                    if (i + 1 < input.length()) {
                        char next = input.charAt(i + 1);
                        if (next == '"' || next == '\\') {
                            currentArg.append(next);
                            i++; 
                        } else {
                            currentArg.append(c); 
                        }
                    } else {
                        currentArg.append(c);
                    }
                } else {
                    if (i + 1 < input.length()) {
                        currentArg.append(input.charAt(i + 1));
                        i++; 
                    }
                }
                inArg = true;
            } else if (c == ' ' && !inSingleQuotes && !inDoubleQuotes) {
                if (inArg) {
                    args.add(currentArg.toString());
                    currentArg.setLength(0);
                    inArg = false;
                }
            } else {
                currentArg.append(c);
                inArg = true;
            }
        }
        
        if (inArg) {
            args.add(currentArg.toString());
        }
        
        return args;
    }

    private static String getPath(String cmd) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            String[] paths = pathEnv.split(File.pathSeparator);
            for (String dir : paths) {
                Path filePath = Paths.get(dir, cmd);
                if (Files.isRegularFile(filePath) && Files.isExecutable(filePath)) {
                    return filePath.toString();
                }
            }
        }
        return null;
    }
}