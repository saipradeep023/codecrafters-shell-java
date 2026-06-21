import java.util.Scanner;
import java.util.HashSet;
import java.io.File;
import java.nio.file.Paths;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scn = new Scanner(System.in);
        HashSet<String> inBuilt = new HashSet<>();
        inBuilt.add("type");
        inBuilt.add("exit");
        inBuilt.add("echo");
        inBuilt.add("pwd");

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
                System.out.println(Paths.get("").toAbsolutePath().toString());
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