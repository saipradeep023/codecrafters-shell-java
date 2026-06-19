import java.util.Scanner;
import java.util.HashSet;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner scn = new Scanner(System.in);
        HashSet<String> inBuilt = new HashSet<>();
            inBuilt.add("type");
            inBuilt.add("exit");
            inBuilt.add("echo");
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
                    System.out.println(argscmd + ": not found");
                }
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
}
