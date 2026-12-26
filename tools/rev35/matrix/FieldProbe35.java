import com.ethk3.novaonepro.research.slowstage.PositionFieldsR35;
import java.io.*;

public final class FieldProbe35 {
    public static void main(String[] args)throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(System.in));
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(System.out));
        for(int n;(n=in.readInt())!=0;){
            byte[] values=new byte[n*10];in.readFully(values);
            PositionFieldsR35 v=new PositionFieldsR35(values);
            for(int b=0;b<6;b++)for(int k=0;k<10;k++)out.writeInt(v.turns(b,k));
            for(int j=0;j<47;j++)out.writeInt(v.support(j));
            for(int j=0;j<47;j++)for(int i=0;i<100;i++)out.writeDouble(v.at(j,i));
        }
        out.flush();
    }
}
