import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.io.File;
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
            
            List<String> parsedArgs = parseInput(input);
            if (parsedArgs.isEmpty()) continue;
            
            String stdoutFile = null;
            String stderrFile = null;
            boolean isAppendStdout = false; 
            boolean isAppendStderr = false; // Tracks if we should append for stderr
            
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
            
            if (parsedArgs.isEmpty()) continue;

            // Handle initial file validation/creation for stdout
            if (stdoutFile != null) {
                File f = new File(stdoutFile);
                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                if (!isAppendStdout) {
                    Files.writeString(f.toPath(), "");
                } else if (!f.exists()) {
                    f.createNewFile();
                }
            }
            // Handle initial file validation/creation for stderr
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
                break;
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
                if (parsedArgs.size() < 2) continue;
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
                            if (isAppendStdout) {
                                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(f));
                            } else {
                                pb.redirectOutput(f);
                            }
                        } else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }
                        
                        if (stderrFile != null) {
                            File f = new File(stderrFile);
                            if (isAppendStderr) {
                                pb.redirectError(ProcessBuilder.Redirect.appendTo(f));
                            } else {
                                pb.redirectError(f);
                            }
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