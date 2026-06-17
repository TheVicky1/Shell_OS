import java.util.Scanner;
import java.io.File;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class Main {

    private static File currentDirectory = new File(System.getProperty("user.dir"));

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine();

            if (input.equals("exit")) {
                break;
            }

            else if (input.startsWith("cd ")) {

                String path = input.substring(3);

                File dir;

                if (path.equals("~")) {
                    dir = new File(System.getenv("HOME"));
                } else if (path.startsWith("/")) {
                    dir = new File(path);
                } else {
                    dir = new File(currentDirectory, path);
                }

                if (dir.exists() && dir.isDirectory()) {
                    currentDirectory = dir.getCanonicalFile();
                } else {
                    System.out.println("cd: " + path + ": No such file or directory");
                }
            }

            else if (input.equals("pwd")) {
                System.out.println(currentDirectory.getAbsolutePath());
            }

            else if (input.startsWith("echo ")) {

                String text = input.substring(5);

                List<String> echoArgs = parseCommand(text);

                System.out.println(String.join(" ", echoArgs));
            }

            else if (input.startsWith("type ")) {

                String command = input.substring(5);

                if (command.equals("echo")
                        || command.equals("exit")
                        || command.equals("type")
                        || command.equals("pwd")
                        || command.equals("cd")) {

                    System.out.println(command + " is a shell builtin");

                } else {

                    String pathEnv = System.getenv("PATH");
                    String[] paths = pathEnv.split(":");

                    boolean found = false;

                    for (String pathEntry : paths) {
                        File file = new File(pathEntry, command);

                        if (file.exists() && file.canExecute()) {
                            System.out.println(command + " is " + file.getAbsolutePath());
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        System.out.println(command + ": not found");
                    }
                }
            }

            else {

                List<String> parts = parseCommand(input);

                String command = parts.get(0);

                String pathEnv = System.getenv("PATH");
                String[] paths = pathEnv.split(":");

                File executable = null;

                for (String pathEntry : paths) {
                    File file = new File(pathEntry, command);

                    if (file.exists() && file.canExecute()) {
                        executable = file;
                        break;
                    }
                }

                if (executable != null) {

                    Process process = new ProcessBuilder(parts)
                            .directory(currentDirectory)
                            .start();

                    BufferedReader reader =
                            new BufferedReader(
                                    new InputStreamReader(process.getInputStream()));

                    String line;

                    while ((line = reader.readLine()) != null) {
                        System.out.println(line);
                    }

                    process.waitFor();

                } else {
                    System.out.println(input + ": command not found");
                }
            }
        }
    }

    private static List<String> parseCommand(String input) 
    {

        List<String> result = new ArrayList<>();

        StringBuilder current = new StringBuilder();

        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean escaped = false;

        for (char c : input.toCharArray()) {

            if (escaped) 
            {
                current.append(c);
                escaped = false;
                continue;
            }

         if (!inSingleQuotes && c == '\\') 
         {
            escaped = true;
            continue;
         }

        if (c == '\'' && !inDoubleQuotes) {
            inSingleQuotes = !inSingleQuotes;
            continue;
        }

        if (c == '"' && !inSingleQuotes) {
            inDoubleQuotes = !inDoubleQuotes;
            continue;
        }

        if (Character.isWhitespace(c)
                && !inSingleQuotes
                && !inDoubleQuotes) {

            if (current.length() > 0) {
                result.add(current.toString());
                current.setLength(0);
            }
        } else {
            current.append(c);
        }
    }

    if (current.length() > 0) {
        result.add(current.toString());
    }

    return result;
    }
}