package de.davidoster;

import de.judge.opc_ets.OPCClientETS;
import de.judge.opc_ets.Station;

import java.io.*;
import java.util.Scanner;


public class Test {

    public static void main(String[] args) throws Exception {

        OPCClientETS.getInstance().connectToMachine(Station.BF);

        OPCClientETS.getInstance().browseOPCServer();


        InputStream inputStream = OPCClientETS.getInstance().getInputStream();

        Scanner scan = new Scanner(inputStream);

        while (scan.hasNextLine()) {
            String line = scan.nextLine();

            if (line.contains(line)) {
                System.out.println(line);
            }
        }
    }
}