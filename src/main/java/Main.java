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
                if (parsedArgs.size() > 1 && parsedArgs.get(1).equals("0")) {
                    System.exit(0);
                } else {
                    System.exit(0); 
                }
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
                if (targetCmd.equals("exit") || targetCmd.equals("echo") || targetCmd.equals("type") || targetCmd.equals("pwd")) {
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
            // Handle external programs (like cat)
            else {
                String commandPath = getPath(command);
                if (commandPath != null) {
                    try {
                        List<String> runArgs = new ArrayList<>();
                        runArgs.add(commandPath);
                        for (int i = 1; i < parsedArgs.size(); i++) {
                            runArgs.add(parsedArgs.get(i));
                        }
                        
                        ProcessBuilder pb = new ProcessBuilder(runArgs);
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
        boolean hasContent = false; // Tracks if we've built an argument (even if empty like "")

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false; // Close single quote
                } else {
                    currentArg.append(c);
                }
                hasContent = true;
            } else if (inDoubleQuotes) {
                if (c == '"') {
                    inDoubleQuotes = false; // Close double quote
                } else {
                    currentArg.append(c);
                }
                hasContent = true;
            } else {
                // Outside any quotes
                if (c == '\'') {
                    inSingleQuotes = true;
                    hasContent = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    hasContent = true;
                } else if (c == ' ' || c == '\t') {
                    // Space acts as a delimiter only when outside quotes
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

        // Add the trailing argument if there is one remaining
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