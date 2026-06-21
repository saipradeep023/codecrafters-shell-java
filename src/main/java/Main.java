import java.util.Scanner;
import java.util.HashSet;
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

        // Maintain the current working directory explicitly
        String currentDir = Paths.get("").toAbsolutePath().toString();

        while(true){
            System.out.print("$ ");
            String input = scn.nextLine().trim();
            if(input.isEmpty()){
                continue;
            }
            String[] cmdArray = input.split("\\s+",2);
            String cmd = cmdArray[0];
            String argscmd = cmdArray.length > 1 ? cmdArray[1].trim() : "";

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
                System.out.println(argscmd);
            }
            else if(cmd.equals("pwd")){
                System.out.println(currentDir);
            }
            else if(cmd.equals("cd")){
                String pathStr = argscmd;
                
                // Handle the ~ character for home directory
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
                    resolvedPath = Paths.get(currentDir, pathStr).normalize();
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
                        String[] execArgs = input.split("\\s+");
                        ProcessBuilder pb = new ProcessBuilder(execArgs);
                        // Make sure the subprocess executes in our maintained working directory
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