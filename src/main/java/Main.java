import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner scn = new Scanner(System.in);
        while(true){
            System.out.print("$ ");
            String cmd = scn.nextLine();
            if(cmd.equals("exit")){
                System.exit(0);
            }
            if(cmd.startsWith("echo")){
                System.out.println(cmd.substring(5));
            }
            else
                System.out.println(cmd + ": command not found");
        }
    }
}
