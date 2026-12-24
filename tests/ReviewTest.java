import com.gallexy.lingolearn.Review;
public class ReviewTest {
  static void check(boolean v){if(!v)throw new AssertionError();}
  public static void main(String[] args){
    Review a=Review.fresh().grade(4,100);
    check(a.interval==1&&a.due==101&&a.repetitions==1);
    Review b=a.grade(4,101);check(b.interval==6&&b.due==107);
    Review c=b.grade(5,107);check(c.interval>6&&c.repetitions==3);
    Review d=c.grade(1,108);check(d.interval==1&&d.repetitions==0&&d.due==109);
    for(int i=0;i<20;i++)d=d.grade(0,i);check(d.ease>=1.3);
    System.out.println("SM-2 scheduling tests passed");
  }
}
