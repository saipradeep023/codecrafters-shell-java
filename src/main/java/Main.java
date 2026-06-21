import java.util.Scanner;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;

public class Main {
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

            String cmd = argsList.get(0);
            String argscmd = argsList.size() > 1 ? argsList.get(1) : "";

            if(cmd.equals("type")){
                if(inBuilt.contains(argscmd)){
                    System.out.println(argscmd + " is a shell builtin");
                }
                else{
                    String pathEnv = System.getenv("PATH");
                    boolean found = false;
                    
                    if (pathEnv != null) {
                        String[] paths = pathEnv.split(File.pathSeparator);
                        for (String dir : paths) {
                            File file = new File(dir, argscmd);
                            if (file.exists() && file.isFile() && file.canExecute()) {
                                System.out.println(argscmd + " is " + file.getAbsolutePath());
                                found = true;
                                break;
                            }
                        }
                    }
                    
                    if (!found) {
                        System.out.println(argscmd + ": not found");
                    }
                }
            }
            else if(cmd.equals("exit")){
                System.exit(0);
            }
            else if(cmd.equals("echo")){
                System.out.println(String.join(" ", argsList.subList(1, argsList.size())));
            }
            else if(cmd.equals("pwd")){
                System.out.println(currentDir);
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
                        String[] execArgs = argsList.toArray(new String[0]);
                        ProcessBuilder pb = new ProcessBuilder(execArgs);
                        pb.directory(new File(currentDir));
                        pb.inheritIO();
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