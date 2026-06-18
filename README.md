# Shell-OS 🐚

[![Java Version](https://img.shields.io/badge/Java-26-orange.svg?style=flat-square)](https://openjdk.org/)
[![Build Tool](https://img.shields.io/badge/Build-Maven-blue.svg?style=flat-square)](https://maven.apache.org/)
[![Platform](https://img.shields.io/badge/Platform-Cross%20Platform-green.svg?style=flat-square)]()

A robust, custom Command-Line Shell implementation written in Java 26. This project is built as a complete Unix-like command-line interpreter, showcasing advanced system programming patterns in Java, such as process management, pipeline execution, job control, and stream redirection.

---

## 🚀 Key Features

*   **Interactive Command Loop:** Displays a standard dynamic prompt (`$ `), waits for user input, and manages background job state checks before prompting.
*   **Built-in Commands:**
    *   `cd <directory>`: Supports relative paths, absolute paths, directory normalization, and home directory navigation (`~`).
    *   `pwd`: Displays the absolute path of the current working directory.
    *   `echo <text>`: Prints arguments with redirection support.
    *   `type <command>`: Checks if a command is a shell builtin or resolves its executable path on the system's `PATH`.
    *   `jobs`: Lists all running and recently completed background jobs.
    *   `exit`: Terminates the shell session.
*   **Advanced Argument Parsing:**
    *   Handles single quotes (`'...'`) and double quotes (`"..."`) to preserve spaces.
    *   Processes escape sequences (`\`) both outside and inside double quotes.
*   **Input/Output Redirection:**
    *   Stdout redirection: Overwrite (`>` or `1>`) and Append (`>>` or `1>>`).
    *   Stderr redirection: Overwrite (`2>`) and Append (`2>>`).
*   **Multi-Command Piping:**
    *   Supports chaining arbitrary commands using `|` (e.g., `cat file.txt | grep text | wc -l`).
    *   Concurrently runs multiple pipeline segments, feeding the output of each process into the input of the next.
    *   Seamlessly integrates builtins and external executables within the same pipeline.
*   **Background Jobs & Job Control:**
    *   Runs processes asynchronously when suffixed with `&` (e.g., `sleep 10 &`).
    *   Spawns background processes, assigns a unique job ID, and displays the system process ID (PID).
    *   Asynchronously monitors active background jobs and reports status updates (e.g., `[1]+ Done`) automatically before rendering the next prompt.

---

## 🏗️ Architecture & Execution Flow

The shell is structured as an event loop that continuously reads, parses, and evaluates user input. The execution sequence is visualized below:

```mermaid
graph TD
    %% Styling
    classDef default fill:#1E1E2E,stroke:#CDD6F4,stroke-width:2px,color:#CDD6F4;
    classDef startEnd fill:#F5E0DC,stroke:#F2CDCD,stroke-width:2px,color:#11111B;
    classDef branch fill:#F9E2AF,stroke:#FAE3B0,stroke-width:2px,color:#11111B;
    classDef execution fill:#89B4FA,stroke:#96CDFB,stroke-width:2px,color:#11111B;
    
    Start([Start Shell Loop]) :::startEnd --> Jobs[Asynchronously Check & Print Completed Background Jobs]:::execution
    Jobs --> Prompt[Display '$ ' Prompt & Wait for User Input]:::execution
    Prompt --> Read[Read Line from Scanner]:::execution
    Read --> EmptyCheck{Is Input Empty?}:::branch
    
    EmptyCheck -- Yes --> Start
    EmptyCheck -- No --> Parse[Tokenize Input: Handle Quotes & Escapes]:::execution
    
    Parse --> BgCheck{Ends with '&'?}:::branch
    BgCheck -- Yes --> SetBg[Set background = true <br> Remove '&' token]:::execution
    BgCheck -- No --> SetFg[Set background = false]:::execution
    
    SetBg --> PipeCheck{Contains pipe '|'?}:::branch
    SetFg --> PipeCheck
    
    PipeCheck -- Yes --> ExecPipe[Split into Segments & Execute Pipeline <br> concurrent threads for piped streams]:::execution
    ExecPipe --> Start
    
    PipeCheck -- No --> Redir[Extract Redirection Info <br> stdout/stderr, overwrite/append]:::execution
    Redir --> BuiltinCheck{Is Command a Builtin?}:::branch
    
    BuiltinCheck -- Yes --> ExecBuiltin[Execute Builtin Command <br> cd, pwd, type, echo, jobs, exit]:::execution
    ExecBuiltin --> Start
    
    BuiltinCheck -- No --> FindPath[Search Command in System PATH]:::execution
    FindPath --> PathCheck{Executable Found?}:::branch
    
    FindPath --> PathCheck
    PathCheck -- Yes --> SetupProc[Configure ProcessBuilder with directories and redirections]:::execution
    PathCheck -- No --> ErrorCmd[Print command not found error]:::execution
    ErrorCmd --> Start
    
    SetupProc --> StartProc{Is Background Job?}:::branch
    StartProc -- Yes --> BgRun[Launch Process <br> Add to backgroundJobs list <br> Print job ID & PID]:::execution
    StartProc -- No --> FgRun[Launch Process & Wait for Completion]:::execution
    
    BgRun --> Start
    FgRun --> Start
```

---

## 🛠️ Deep Dive: Pipelines & Threading

Pipeline execution (`|`) connects multiple commands together. The shell handles pipelines using a dedicated abstraction (`PipelineProcess`):

```
       +------------------+                   +------------------+
       |  Left Process    |                   |  Right Process   |
       |  (e.g., cat)     |                   |  (e.g., grep)    |
       |                  |                   |                  |
       |  Stdout Stream   |==[ Pump Thread ]==>  Stdin Stream    |
       +------------------+                   +------------------+
```

1.  **Pipeline Segmentation:** The command list is split using the pipe (`|`) operator into segment lists.
2.  **Concurrency:** Each segment (builtin or external process) is executed concurrently:
    *   **External Processes:** Wrapped in `ExternalPipelineProcess`, wrapping `java.lang.Process`.
    *   **Builtin Commands:** Run inside a separate thread via `BuiltinPipelineProcess` utilizing `PipedInputStream` and `PipedOutputStream` to redirect standard input/output streams dynamically.
3.  **Data Pump Threads:** Dedicated daemon threads continuously read from the output stream of the left process and write to the input stream of the right process.

---

## 📦 How to Build & Run Locally

### Prerequisites

*   **Java JDK 26** or newer (preview features enabled).
*   **Apache Maven** installed.

### Compilation

Compile the project and bundle it into a runnable JAR file using Maven:

```bash
mvn clean package -Ddir=./target
```

### Running the Shell

To start the shell, execute the generated JAR file:

```bash
java --enable-native-access=ALL-UNNAMED --enable-preview -jar ./target/codecrafters-shell.jar
```

Or run the local utility helper script:

```bash
./your_program.sh
```

---

## 🖥️ Usage Examples

Here are some commands you can try in Shell-OS:

```bash
# 1. Navigation and builtins
$ pwd
/Users/developer/Shell_OS
$ cd src
$ pwd
/Users/developer/Shell_OS/src
$ type cd
cd is a shell builtin

# 2. Argument Parsing (with quotes and spaces)
$ echo "Hello   'World' from Shell-OS"
Hello   'World' from Shell-OS

# 3. Output & Error Redirections
$ echo "Output redirection test" > output.txt
$ cat output.txt
Output redirection test
$ ls non_existent_file 2> error.log
$ cat error.log
ls: non_existent_file: No such file or directory

# 4. Multi-Command Pipelines
$ echo -e "apple\nbanana\ncherry" | grep "an"
banana

# 5. Background Jobs
$ sleep 5 &
[1] 12345
$ jobs
[1]+  Running                 sleep 5 &
# Wait 5 seconds...
[1]+  Done                    sleep 5
```

---

## 📂 Project Structure

```
.
├── .codecrafters/             # CodeCrafters build and execution scripts
├── pom.xml                   # Maven project configuration (Java 26 features enabled)
├── your_program.sh           # Local entrypoint shell script
├── README.md                 # Project documentation (this file)
└── src/
    └── main/
        └── java/
            └── Main.java     # Core Shell implementation (Loop, Parser, Pipelines, Jobs)
```
