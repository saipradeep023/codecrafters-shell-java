import java.util.Scanner;
import java.util.HashSet;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner scn = new Scanner(System.in);
        while(true){
            System.out.print("$ ");
            String command = scn.nextLine();

            if (command.equals("exit")) {
                break;
            } else if (command.startsWith("echo")) {
                System.out.println(command.substring(5));
            } else if (command.startsWith("type")) {
                String typeArg = command.substring(5);
                System.out.println(type(typeArg));
            } else {
                System.out.println(command + ": command not found");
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

        boolean isBuiltIn = false;
        for (int i = 0; i < pDirectories.length; i++) {
            File file = new File(pDirectories[i], cmd);
            if (file.exists() && file.canExecute()) {
                return cmd + " is " + file.getAbsolutePath();
            }
        }

        return cmd + ": not found";
    }
}
