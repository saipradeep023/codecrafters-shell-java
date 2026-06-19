import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner scn = new Scanner(System.in);
        while(true){
            System.out.print("$ ");
            String cmd = scn.nextLine();
            HashSet<String> inBuilt = new HashSet<>();
            inBuilt.add("type");
            inBuilt.add("exit");
            inBuilt.add("echo");
            if(cmd.startsWith("type")){
                if(inBuilt.contains(cmd.substring(5))){
                    System.out.println(cmd.substring(5) + " is a shell builtin");
                }
                else{
                    System.out.println(cmd.substring(5) + ": not found");
                }
            }
            else if(cmd.equals("exit")){
                System.exit(0);
            }
            else if(cmd.startsWith("echo")){
                System.out.println(cmd.substring(5));
            }
            else{
                System.out.println(cmd + ": command not found");
            }
        }
    }
}
