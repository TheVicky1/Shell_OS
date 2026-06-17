import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.io.File;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                continue;
            }

            // Parse the input into arguments respecting single and double quotes
            List<String> parsedArgs = parseArguments(input);
            if (parsedArgs.isEmpty()) {
                continue;
            }

            String command = parsedArgs.get(0);

            // Handle 'exit'
            if (command.equals("exit")) {
                System.exit(0);
            } 
            // Handle 'echo'
            else if (command.equals("echo")) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < parsedArgs.size(); i++) {
                    sb.append(parsedArgs.get(i));
                    if (i < parsedArgs.size() - 1) {
                        sb.append(" ");
                    }
                }
                System.out.println(sb.toString());
            } 
            // Handle 'type'
            else if (command.equals("type")) {
                if (parsedArgs.size() < 2) {
                    continue;
                }
                String targetCmd = parsedArgs.get(1);
                if (targetCmd.equals("exit") || targetCmd.equals("echo") || targetCmd.equals("type") || targetCmd.equals("pwd") || targetCmd.equals("cd")) {
                    System.out.println(targetCmd + " is a shell builtin");
                } else {
                    String path = getPath(targetCmd);
                    if (path != null) {
                        System.out.println(targetCmd + " is " + path);
                    } else {
                        System.out.println(targetCmd + ": not found");
                    }
                }
            } 
            // Handle 'pwd'
            else if (command.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
            }
            // Handle 'cd'
            else if (command.equals("cd")) {
                String targetDir = parsedArgs.size() > 1 ? parsedArgs.get(1) : System.getenv("HOME");
                
                if (targetDir.equals("~")) {
                    targetDir = System.getenv("HOME");
                }

                File dir = new File(targetDir);
                if (!dir.isAbsolute()) {
                    dir = new File(System.getProperty("user.dir"), targetDir);
                }

                if (dir.exists() && dir.isDirectory()) {
                    System.setProperty("user.dir", dir.getCanonicalPath());
                } else {
                    System.out.println("cd: " + targetDir + ": No such file or directory");
                }
            }
            // Handle external programs
            else {
                String commandPath = getPath(command);
                if (commandPath != null) {
                    try {
                        List<String> runArgs = new ArrayList<>();
                        // FIX: Pass the original command name as Arg #0, not the absolute path
                        runArgs.add(command); 
                        for (int i = 1; i < parsedArgs.size(); i++) {
                            runArgs.add(parsedArgs.get(i));
                        }
                        
                        ProcessBuilder pb = new ProcessBuilder(runArgs);
                        // Ensure ProcessBuilder uses the resolved absolute path to find the executable
                        pb.command().set(0, commandPath);
                        
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(command + ": command not found");
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }
    }

    // Custom parser to properly extract arguments with mixed quoting types
    private static List<String> parseArguments(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean hasContent = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    currentArg.append(c);
                }
                hasContent = true;
            } else if (inDoubleQuotes) {
                if (c == '"') {
                    inDoubleQuotes = false;
                } else {
                    currentArg.append(c);
                }
                hasContent = true;
            } else {
                if (c == '\'') {
                    inSingleQuotes = true;
                    hasContent = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    hasContent = true;
                } else if (c == ' ' || c == '\t') {
                    if (hasContent) {
                        args.add(currentArg.toString());
                        currentArg.setLength(0);
                        hasContent = false;
                    }
                } else {
                    currentArg.append(c);
                    hasContent = true;
                }
            }
        }

        if (hasContent) {
            args.add(currentArg.toString());
        }

        return args;
    }

    // Helper method to look up commands in the system PATH env variable
    private static String getPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        String[] paths = pathEnv.split(File.pathSeparator);
        for (String path : paths) {
            File file = new File(path, command);
            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }
        return null;
    }
}