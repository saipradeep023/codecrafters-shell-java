import java.util.Scanner;
import java.util.HashSet;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner scn = new Scanner(System.in);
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
                System.out.println(type(argscmd));
            }
            else if(cmd.equals("exit")){
                System.exit(0);
            }
            else if(cmd.equals("echo")){
                System.out.println(argscmd);
            }
            else{
                System.out.println(cmd + ": command not found");
            }
        }
    }
    public static String type(String cmd){
        String[] commands = {"exit", "echo", "type"};
        String path = System.getenv("PATH");
        String[] pDirectories = path.split(":");

        for (int i = 0; i < commands.length; i++) {
            if (commands[i].equals(cmd)) {
                return cmd + " is a shell builtin";
            }
        }

        for (int i = 0; i < pDirectories.length; i++) {
            File file = new File(pDirectories[i], cmd);
            if (file.exists() && file.canExecute()) {
                return cmd + " is " + file.getAbsolutePath();
            }
        }

        return cmd + ": not found";
    }
}
