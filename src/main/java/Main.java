import java.util.*;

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
            String[] cmdArray = input.split("\\s+");
            String cmd = cmdArray[0];
            String[] args = Arrays.copyOfRange(cmdArray,1,cmdArray.length);
            if(cmd.equals("type")){
                if(inBuilt.contains(args[0])){
                    System.out.println(args[0] + " is a shell builtin");
                }
                else{
                    System.out.println(args[0] + ": not found");
                }
            }
            else if(cmd.equals("exit")){
                System.exit(0);
            }
            else if(cmd.equals("echo")){
                System.out.println(cmd.substring(5));
            }
            else{
                System.out.println(cmd + ": command not found");
            }
        }
    }
}
