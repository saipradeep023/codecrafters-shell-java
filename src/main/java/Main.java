import java.util.Scanner;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

public class Main {
    private static void printOutput(String text, String redirectFile) {
        if (redirectFile != null) {
            try {
                File f = new File(redirectFile);
                if (f.getParentFile() != null) {
                    f.getParentFile().mkdirs();
                }
                Files.writeString(f.toPath(), text + "\n", StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            } catch (Exception e) {
            }
        } else {
            System.out.println(text);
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

        String currentDir = Paths.get("").toAbsolutePath().toString();

        while(true){
            System.out.print("$ ");
            String input = scn.nextLine().trim();
            if(input.isEmpty()){
                continue;
            }

            List<String> argsList = new ArrayList<>();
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
                } else if (Character.isWhitespace(c)) {
                    if (inSingleQuotes || inDoubleQuotes) {
                        currentArg.append(c);
                        inArg = true;
                    } else if (inArg) {
                        argsList.add(currentArg.toString());
                        currentArg.setLength(0);
                        inArg = false;
                    }
                } else {
                    currentArg.append(c);
                    inArg = true;
                }
            }
            if (inArg) {
                argsList.add(currentArg.toString());
            }

            if (argsList.isEmpty()) {
                continue;
            }

            String redirectFile = null;
            List<String> commandArgs = new ArrayList<>();
            for (int i = 0; i < argsList.size(); i++) {
                String arg = argsList.get(i);
                if ((arg.equals(">") || arg.equals("1>")) && i + 1 < argsList.size()) {
                    redirectFile = argsList.get(i + 1);
                    i++; 
                } else {
                    commandArgs.add(arg);
                }
            }

            if (commandArgs.isEmpty()) {
                continue;
            }

            String cmd = commandArgs.get(0);
            String argscmd = commandArgs.size() > 1 ? commandArgs.get(1) : "";

            if(cmd.equals("type")){
                String output = "";
                if(inBuilt.contains(argscmd)){
                    output = argscmd + " is a shell builtin";
                }
                else{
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
                    
                    if (!found) {
                        output = argscmd + ": not found";
                    }
                }
                printOutput(output, redirectFile);
            }
            else if(cmd.equals("exit")){
                System.exit(0);
            }
            else if(cmd.equals("echo")){
                printOutput(String.join(" ", commandArgs.subList(1, commandArgs.size())), redirectFile);
            }
            else if(cmd.equals("pwd")){
                printOutput(currentDir, redirectFile);
            }
            else if(cmd.equals("cd")){
                String pathStr = argscmd;
                
                if (pathStr.startsWith("~")) {
                    String homeDir = System.getenv("HOME");
                    if (homeDir == null) {
                        homeDir = System.getProperty("user.home");
                    }
                    pathStr = pathStr.replaceFirst("^~", homeDir);
                }

                Path resolvedPath;
                if (Paths.get(pathStr).isAbsolute()) {
                    resolvedPath = Paths.get(pathStr).normalize();
                } else {
                    resolvedPath = Paths.get(currentDir).resolve(pathStr).normalize();
                }

                if (Files.exists(resolvedPath) && Files.isDirectory(resolvedPath)) {
                    currentDir = resolvedPath.toAbsolutePath().toString();
                } else {
                    System.out.println("cd: " + argscmd + ": No such file or directory");
                }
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
                        pb.directory(new File(currentDir));
                        
                        if (redirectFile != null) {
                            File f = new File(redirectFile);
                            if (f.getParentFile() != null) {
                                f.getParentFile().mkdirs();
                            }
                            pb.redirectOutput(f);
                        } else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }
                        
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                    }
                } else {
                    System.out.println(cmd + ": command not found");
                }
            }
        }
    }
}