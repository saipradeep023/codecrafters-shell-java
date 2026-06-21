import java.util.Scanner;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CopyOnWriteArrayList;

public class Main {
    static class Job {
        int id;
        long pid;
        String command;
        String status;
        Process process;

        Job(int id, long pid, String command, String status, Process process) {
            this.id = id;
            this.pid = pid;
            this.command = command;
            this.status = status;
            this.process = process;
        }
    }

    private static void printOutput(String text, String redirectFile, boolean append) {
        if (redirectFile != null) {
            try {
                File f = new File(redirectFile);
                if (f.getParentFile() != null) {
                    f.getParentFile().mkdirs();
                }
                StandardOpenOption opt = append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING;
                Files.writeString(f.toPath(), text + "\n", StandardOpenOption.CREATE, opt);
            } catch (Exception e) {
            }
        } else {
            System.out.println(text);
        }
    }

    private static void initErrorFile(String filePath, boolean append) {
        try {
            File f = new File(filePath);
            if (f.getParentFile() != null) {
                f.getParentFile().mkdirs();
            }
            if (!append) {
                Files.writeString(f.toPath(), "", StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            } else if (!f.exists()) {
                Files.writeString(f.toPath(), "", StandardOpenOption.CREATE);
            }
        } catch (Exception e) {
        }
    }

    private static void pump(InputStream in, OutputStream out) {
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                out.flush();
            }
        } catch (Exception e) {
        }
    }

    public static void main(String[] args) throws Exception {
        Scanner scn = new Scanner(System.in);
        HashSet<String> inBuilt = new HashSet<>();
        inBuilt.add("type");
        inBuilt.add("exit");
        inBuilt.add("echo");
        inBuilt.add("pwd");
        inBuilt.add("cd");
        inBuilt.add("jobs");

        String[] curDir = { Paths.get("").toAbsolutePath().toString() };
        // Use CopyOnWriteArrayList to prevent ConcurrentModificationException in background pipelines
        List<Job> jobsList = new CopyOnWriteArrayList<>();

        while(true){
            List<Job> toRemovePrompt = new ArrayList<>();
            for (int i = 0; i < jobsList.size(); i++) {
                Job j = jobsList.get(i);
                if (j.process != null && !j.process.isAlive()) {
                    char marker = ' ';
                    if (i == jobsList.size() - 1) marker = '+';
                    else if (i == jobsList.size() - 2) marker = '-';
                    
                    String cmdStr = j.command.trim();
                    if (cmdStr.endsWith("&")) {
                        cmdStr = cmdStr.substring(0, cmdStr.length() - 1).trim();
                    }
                    System.out.println(String.format("[%d]%c  Done                    %s", j.id, marker, cmdStr));
                    toRemovePrompt.add(j);
                }
            }
            jobsList.removeAll(toRemovePrompt);

            System.out.print("$ ");
            String input = scn.nextLine().trim();
            if(input.isEmpty()){
                continue;
            }

            List<List<String>> pipelineArgs = new ArrayList<>();
            List<String> currentCmdArgs = new ArrayList<>();
            StringBuilder currentArg = new StringBuilder();
            boolean inSingleQuotes = false;
            boolean inDoubleQuotes = false;
            boolean isEscaped = false;
            boolean inArg = false;

            for (int i = 0; i < input.length(); i++) {
                char c = input.charAt(i);

                if (isEscaped) {
                    currentArg.append(c);
                    isEscaped = false;
                    inArg = true;
                } else if (c == '\\') {
                    if (inSingleQuotes) {
                        currentArg.append(c);
                        inArg = true;
                    } else if (inDoubleQuotes) {
                        if (i + 1 < input.length()) {
                            char next = input.charAt(i + 1);
                            if (next == '"' || next == '\\' || next == '$' || next == '`' || next == '\n') {
                                currentArg.append(next);
                                i++; 
                            } else {
                                currentArg.append(c);
                            }
                        } else {
                            currentArg.append(c);
                        }
                        inArg = true;
                    } else {
                        isEscaped = true;
                        inArg = true;
                    }
                } else if (c == '\'') {
                    if (!inDoubleQuotes) {
                        inSingleQuotes = !inSingleQuotes;
                        inArg = true;
                    } else {
                        currentArg.append(c);
                        inArg = true;
                    }
                } else if (c == '"') {
                    if (!inSingleQuotes) {
                        inDoubleQuotes = !inDoubleQuotes;
                        inArg = true;
                    } else {
                        currentArg.append(c);
                        inArg = true;
                    }
                } else if (c == '|' && !inSingleQuotes && !inDoubleQuotes) {
                    if (inArg) {
                        currentCmdArgs.add(currentArg.toString());
                        currentArg.setLength(0);
                        inArg = false;
                    }
                    pipelineArgs.add(currentCmdArgs);
                    currentCmdArgs = new ArrayList<>();
                } else if (Character.isWhitespace(c)) {
                    if (inSingleQuotes || inDoubleQuotes) {
                        currentArg.append(c);
                        inArg = true;
                    } else if (inArg) {
                        currentCmdArgs.add(currentArg.toString());
                        currentArg.setLength(0);
                        inArg = false;
                    }
                } else {
                    currentArg.append(c);
                    inArg = true;
                }
            }
            if (inArg) {
                currentCmdArgs.add(currentArg.toString());
            }
            if (!currentCmdArgs.isEmpty() || pipelineArgs.isEmpty()) {
                pipelineArgs.add(currentCmdArgs);
            }

            if (pipelineArgs.isEmpty() || pipelineArgs.get(0).isEmpty()) {
                continue;
            }

            List<String> lastCmdArgs = pipelineArgs.get(pipelineArgs.size() - 1);
            boolean runInBackground = false;
            String jobCommand = input;
            if (!lastCmdArgs.isEmpty() && lastCmdArgs.get(lastCmdArgs.size() - 1).equals("&")) {
                runInBackground = true;
                lastCmdArgs.remove(lastCmdArgs.size() - 1);
            }

            if (lastCmdArgs.isEmpty() && pipelineArgs.size() == 1) {
                continue;
            }

            if (pipelineArgs.size() == 1) {
                List<String> argsList1 = pipelineArgs.get(0);
                if (argsList1.isEmpty()) continue;
                
                String redirectOutputFile = null;
                String redirectErrorFile = null;
                boolean appendOutput = false;
                boolean appendError = false;
                List<String> commandArgs = new ArrayList<>();
                
                for (int i = 0; i < argsList1.size(); i++) {
                    String arg = argsList1.get(i);
                    if ((arg.equals(">") || arg.equals("1>")) && i + 1 < argsList1.size()) {
                        redirectOutputFile = argsList1.get(i + 1);
                        appendOutput = false;
                        i++; 
                    } else if ((arg.equals(">>") || arg.equals("1>>")) && i + 1 < argsList1.size()) {
                        redirectOutputFile = argsList1.get(i + 1);
                        appendOutput = true;
                        i++; 
                    } else if (arg.equals("2>") && i + 1 < argsList1.size()) {
                        redirectErrorFile = argsList1.get(i + 1);
                        appendError = false;
                        i++;
                    } else if (arg.equals("2>>") && i + 1 < argsList1.size()) {
                        redirectErrorFile = argsList1.get(i + 1);
                        appendError = true;
                        i++;
                    } else {
                        commandArgs.add(arg);
                    }
                }

                if (commandArgs.isEmpty()) continue;
                String cmd = commandArgs.get(0);
                String argscmd = commandArgs.size() > 1 ? commandArgs.get(1) : "";

                if(cmd.equals("type")){
                    if (redirectErrorFile != null) initErrorFile(redirectErrorFile, appendError);
                    String output = "";
                    if(inBuilt.contains(argscmd)){
                        output = argscmd + " is a shell builtin";
                    } else {
                        String pathEnv = System.getenv("PATH");
                        boolean found = false;
                        if (pathEnv != null) {
                            String[] paths = pathEnv.split(File.pathSeparator);
                            for (String dir : paths) {
                                File file = new File(dir, argscmd);
                                if (file.exists() && file.isFile() && file.canExecute()) {
                                    output = argscmd + " is " + file.getAbsolutePath();
                                    found = true;
                                    break;
                                }
                            }
                        }
                        if (!found) output = argscmd + ": not found";
                    }
                    printOutput(output, redirectOutputFile, appendOutput);
                }
                else if(cmd.equals("exit")){
                    System.exit(0);
                }
                else if(cmd.equals("echo")){
                    if (redirectErrorFile != null) initErrorFile(redirectErrorFile, appendError);
                    printOutput(String.join(" ", commandArgs.subList(1, commandArgs.size())), redirectOutputFile, appendOutput);
                }
                else if(cmd.equals("pwd")){
                    if (redirectErrorFile != null) initErrorFile(redirectErrorFile, appendError);
                    printOutput(curDir[0], redirectOutputFile, appendOutput);
                }
                else if(cmd.equals("cd")){
                    if (redirectErrorFile != null) initErrorFile(redirectErrorFile, appendError);
                    String pathStr = argscmd;
                    if (pathStr.startsWith("~")) {
                        String homeDir = System.getenv("HOME");
                        if (homeDir == null) homeDir = System.getProperty("user.home");
                        pathStr = pathStr.replaceFirst("^~", homeDir);
                    }
                    Path resolvedPath;
                    if (Paths.get(pathStr).isAbsolute()) {
                        resolvedPath = Paths.get(pathStr).normalize();
                    } else {
                        resolvedPath = Paths.get(curDir[0]).resolve(pathStr).normalize();
                    }
                    if (Files.exists(resolvedPath) && Files.isDirectory(resolvedPath)) {
                        curDir[0] = resolvedPath.toAbsolutePath().toString();
                    } else {
                        String errText = "cd: " + argscmd + ": No such file or directory";
                        if (redirectErrorFile != null) {
                            try {
                                StandardOpenOption opt = appendError ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING;
                                Files.writeString(Paths.get(redirectErrorFile), errText + "\n", StandardOpenOption.CREATE, opt);
                            } catch (Exception e) {}
                        } else {
                            System.out.println(errText);
                        }
                    }
                }
                else if(cmd.equals("jobs")){
                    if (redirectErrorFile != null) initErrorFile(redirectErrorFile, appendError);
                    
                    List<Job> toRemoveJobs = new ArrayList<>();
                    StringBuilder output = new StringBuilder();
                    
                    for (int i = 0; i < jobsList.size(); i++) {
                        Job j = jobsList.get(i);
                        char marker = ' ';
                        if (i == jobsList.size() - 1) marker = '+';
                        else if (i == jobsList.size() - 2) marker = '-';
                        
                        // Check status inline, append linearly by ID.
                        if (j.process != null && !j.process.isAlive()) {
                            String cmdStr = j.command.trim();
                            if (cmdStr.endsWith("&")) {
                                cmdStr = cmdStr.substring(0, cmdStr.length() - 1).trim();
                            }
                            output.append(String.format("[%d]%c  Done                    %s", j.id, marker, cmdStr));
                            toRemoveJobs.add(j);
                        } else {
                            output.append(String.format("[%d]%c  Running                 %s", j.id, marker, j.command));
                        }
                        
                        if (i < jobsList.size() - 1) output.append("\n");
                    }
                    
                    String finalOutput = output.toString();
                    if (!finalOutput.isEmpty()) {
                        printOutput(finalOutput, redirectOutputFile, appendOutput);
                    } else if (redirectOutputFile != null) {
                        try {
                            File f = new File(redirectOutputFile);
                            if (f.getParentFile() != null) f.getParentFile().mkdirs();
                            StandardOpenOption opt = appendOutput ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING;
                            if (!appendOutput || !f.exists()) Files.writeString(f.toPath(), "", StandardOpenOption.CREATE, opt);
                        } catch (Exception e) {}
                    }
                    
                    jobsList.removeAll(toRemoveJobs);
                }
                else{
                    String pathEnv = System.getenv("PATH");
                    boolean found = false;
                    if (pathEnv != null) {
                        String[] paths = pathEnv.split(File.pathSeparator);
                        for (String dir : paths) {
                            File file = new File(dir, cmd);
                            if (file.exists() && file.isFile() && file.canExecute()) {
                                found = true;
                                break;
                            }
                        }
                    }
                    if (found) {
                        try {
                            String[] execArgs = commandArgs.toArray(new String[0]);
                            ProcessBuilder pb = new ProcessBuilder(execArgs);
                            pb.directory(new File(curDir[0]));
                            if (redirectOutputFile != null) {
                                File f = new File(redirectOutputFile);
                                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                                pb.redirectOutput(appendOutput ? ProcessBuilder.Redirect.appendTo(f) : ProcessBuilder.Redirect.to(f));
                            } else pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                            
                            if (redirectErrorFile != null) {
                                File f = new File(redirectErrorFile);
                                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                                pb.redirectError(appendError ? ProcessBuilder.Redirect.appendTo(f) : ProcessBuilder.Redirect.to(f));
                            } else pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                            
                            pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                            Process process = pb.start();
                            if (runInBackground) {
                                int newJobId = 1;
                                if (!jobsList.isEmpty()) {
                                    int maxId = 0;
                                    for (Job j : jobsList) if (j.id > maxId) maxId = j.id;
                                    newJobId = maxId + 1;
                                }
                                System.out.println("[" + newJobId + "] " + process.pid());
                                jobsList.add(new Job(newJobId, process.pid(), jobCommand, "Running", process));
                            } else process.waitFor();
                        } catch (Exception e) {}
                    } else {
                        if (redirectErrorFile != null) initErrorFile(redirectErrorFile, appendError);
                        System.out.println(cmd + ": command not found");
                    }
                }
            } else {
                List<Thread> waitThreads = new ArrayList<>();
                InputStream previousIn = null;
                
                for (int pIdx = 0; pIdx < pipelineArgs.size(); pIdx++) {
                    List<String> rawArgs = pipelineArgs.get(pIdx);
                    String redirectOutputFile = null;
                    String redirectErrorFile = null;
                    boolean appendOutput = false;
                    boolean appendError = false;
                    List<String> commandArgs = new ArrayList<>();
                    
                    for (int i = 0; i < rawArgs.size(); i++) {
                        String arg = rawArgs.get(i);
                        if ((arg.equals(">") || arg.equals("1>")) && i + 1 < rawArgs.size()) {
                            redirectOutputFile = rawArgs.get(i + 1);
                            appendOutput = false;
                            i++; 
                        } else if ((arg.equals(">>") || arg.equals("1>>")) && i + 1 < rawArgs.size()) {
                            redirectOutputFile = rawArgs.get(i + 1);
                            appendOutput = true;
                            i++; 
                        } else if (arg.equals("2>") && i + 1 < rawArgs.size()) {
                            redirectErrorFile = rawArgs.get(i + 1);
                            appendError = false;
                            i++;
                        } else if (arg.equals("2>>") && i + 1 < rawArgs.size()) {
                            redirectErrorFile = rawArgs.get(i + 1);
                            appendError = true;
                            i++;
                        } else {
                            commandArgs.add(arg);
                        }
                    }
                    
                    if (commandArgs.isEmpty()) continue;
                    
                    String cmd = commandArgs.get(0);
                    String argscmd = commandArgs.size() > 1 ? commandArgs.get(1) : "";

                    boolean isLast = (pIdx == pipelineArgs.size() - 1);
                    PipedInputStream pis = null;
                    PipedOutputStream pos = null;
                    if (!isLast) {
                        pis = new PipedInputStream();
                        pos = new PipedOutputStream(pis);
                    }

                    final InputStream currentIn = (pIdx == 0) ? System.in : previousIn;
                    final OutputStream currentOut = isLast ? System.out : pos;
                    final String outRedir = redirectOutputFile;
                    final String errRedir = redirectErrorFile;
                    final boolean appOut = appendOutput;
                    final boolean appErr = appendError;
                    final PipedOutputStream finalPos = pos;
                    
                    Runnable task = () -> {
                        OutputStream actualOut = null;
                        OutputStream actualErr = null;
                        try {
                            actualOut = currentOut;
                            if (outRedir != null) actualOut = new FileOutputStream(outRedir, appOut);
                            actualErr = System.err;
                            if (errRedir != null) actualErr = new FileOutputStream(errRedir, appErr);

                            if (inBuilt.contains(cmd)) {
                                if (errRedir != null) initErrorFile(errRedir, appErr);
                                PrintWriter outWriter = new PrintWriter(actualOut, true);
                                PrintWriter errWriter = new PrintWriter(actualErr, true);
                                
                                if (cmd.equals("type")) {
                                    String output = "";
                                    if(inBuilt.contains(argscmd)){
                                        output = argscmd + " is a shell builtin";
                                    } else {
                                        String pathEnv = System.getenv("PATH");
                                        boolean found = false;
                                        if (pathEnv != null) {
                                            String[] paths = pathEnv.split(File.pathSeparator);
                                            for (String dir : paths) {
                                                File file = new File(dir, argscmd);
                                                if (file.exists() && file.isFile() && file.canExecute()) {
                                                    output = argscmd + " is " + file.getAbsolutePath();
                                                    found = true;
                                                    break;
                                                }
                                            }
                                        }
                                        if (!found) output = argscmd + ": not found";
                                    }
                                    outWriter.println(output);
                                } else if (cmd.equals("exit")) {
                                    System.exit(0);
                                } else if (cmd.equals("echo")) {
                                    outWriter.println(String.join(" ", commandArgs.subList(1, commandArgs.size())));
                                } else if (cmd.equals("pwd")) {
                                    outWriter.println(curDir[0]);
                                } else if (cmd.equals("cd")) {
                                    String pathStr = argscmd;
                                    if (pathStr.startsWith("~")) {
                                        String homeDir = System.getenv("HOME");
                                        if (homeDir == null) homeDir = System.getProperty("user.home");
                                        pathStr = pathStr.replaceFirst("^~", homeDir);
                                    }
                                    Path resolvedPath;
                                    if (Paths.get(pathStr).isAbsolute()) resolvedPath = Paths.get(pathStr).normalize();
                                    else resolvedPath = Paths.get(curDir[0]).resolve(pathStr).normalize();
                                    
                                    if (Files.exists(resolvedPath) && Files.isDirectory(resolvedPath)) {
                                        curDir[0] = resolvedPath.toAbsolutePath().toString();
                                    } else {
                                        errWriter.println("cd: " + argscmd + ": No such file or directory");
                                    }
                                } else if (cmd.equals("jobs")) {
                                    List<Job> toRemoveJobs = new ArrayList<>();
                                    for (int i = 0; i < jobsList.size(); i++) {
                                        Job j = jobsList.get(i);
                                        char marker = ' ';
                                        if (i == jobsList.size() - 1) marker = '+';
                                        else if (i == jobsList.size() - 2) marker = '-';
                                        
                                        if (j.process != null && !j.process.isAlive()) {
                                            String cmdStr = j.command.trim();
                                            if (cmdStr.endsWith("&")) {
                                                cmdStr = cmdStr.substring(0, cmdStr.length() - 1).trim();
                                            }
                                            outWriter.println(String.format("[%d]%c  Done                    %s", j.id, marker, cmdStr));
                                            toRemoveJobs.add(j);
                                        } else {
                                            outWriter.println(String.format("[%d]%c  Running                 %s", j.id, marker, j.command));
                                        }
                                    }
                                    jobsList.removeAll(toRemoveJobs);
                                }
                            } else {
                                String pathEnv = System.getenv("PATH");
                                boolean found = false;
                                if (pathEnv != null) {
                                    String[] paths = pathEnv.split(File.pathSeparator);
                                    for (String dir : paths) {
                                        File file = new File(dir, cmd);
                                        if (file.exists() && file.isFile() && file.canExecute()) {
                                            found = true;
                                            break;
                                        }
                                    }
                                }

                                if (!found) {
                                    if (errRedir != null) initErrorFile(errRedir, appErr);
                                    PrintWriter ew = new PrintWriter(actualErr, true);
                                    ew.println(cmd + ": command not found");
                                } else {
                                    ProcessBuilder pb = new ProcessBuilder(commandArgs);
                                    pb.directory(new File(curDir[0]));

                                    if (currentIn == System.in) pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                                    else pb.redirectInput(ProcessBuilder.Redirect.PIPE);

                                    if (outRedir != null) pb.redirectOutput(appOut ? ProcessBuilder.Redirect.appendTo(new File(outRedir)) : ProcessBuilder.Redirect.to(new File(outRedir)));
                                    else if (currentOut == System.out) pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                                    else pb.redirectOutput(ProcessBuilder.Redirect.PIPE);

                                    if (errRedir != null) pb.redirectError(appErr ? ProcessBuilder.Redirect.appendTo(new File(errRedir)) : ProcessBuilder.Redirect.to(new File(errRedir)));
                                    else pb.redirectError(ProcessBuilder.Redirect.INHERIT);

                                    Process p = pb.start();

                                    Thread inPump = null;
                                    if (currentIn != System.in) {
                                        inPump = new Thread(() -> {
                                            pump(currentIn, p.getOutputStream());
                                            try { p.getOutputStream().close(); } catch(Exception e){}
                                        });
                                        inPump.start();
                                    }

                                    Thread outPump = null;
                                    if (outRedir == null && currentOut != System.out) {
                                        final OutputStream finalActualOut = currentOut;
                                        outPump = new Thread(() -> pump(p.getInputStream(), finalActualOut));
                                        outPump.start();
                                    }

                                    p.waitFor();
                                    if (inPump != null) inPump.join();
                                    if (outPump != null) outPump.join();
                                }
                            }
                        } catch (Exception e) {
                        } finally {
                            try { if (actualOut != null && actualOut != System.out && actualOut != currentOut) actualOut.close(); } catch (Exception e){}
                            try { if (actualErr != null && actualErr != System.err) actualErr.close(); } catch (Exception e){}
                            try { if (finalPos != null) finalPos.close(); } catch (Exception e){}
                            try { if (currentIn != System.in && currentIn != null) currentIn.close(); } catch (Exception e){}
                        }
                    };

                    Thread t = new Thread(task);
                    waitThreads.add(t);
                    t.start();
                    previousIn = pis;
                }
                
                if (!runInBackground) {
                    for(Thread t : waitThreads) t.join();
                } else {
                     int newJobId = 1;
                     if (!jobsList.isEmpty()) {
                         int maxId = 0;
                         for (Job j : jobsList) if (j.id > maxId) maxId = j.id;
                         newJobId = maxId + 1;
                     }
                     System.out.println("[" + newJobId + "] 99999");
                }
            }
        }
    }
}