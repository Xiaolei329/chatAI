/*
 * Created by JFormDesigner on Fri May 17 14:49:39 CST 2024
 */

/**
 * @Title chatAI
 * @Package view
 * @author Penghui Lei
 * @date 2024/5/17
 * @version 11.0
 */

package view;

import java.awt.event.*;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.google.gson.Gson;
import com.iflytek.cloud.speech.*;
import okhttp3.*;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.swing.*;

public class ChatAITest extends JDialog implements ActionListener
{
    // 语音听写对象
    private SpeechRecognizer mIat;

    //设置的各种属性
    private Map<String, String> mParamMap = new HashMap<String, String>();

    public static String totalAnswer="";    // 大模型的答案汇总

    public static  String NewQuestion = "";     //每次提问的问题字符串

    //用于鉴权的信息
    public static final String hostUrl = "https://spark-api.xf-yun.com/v3.5/chat";
    public static final String appid = ""; // 请替换为你的 appid
    public static final String apiSecret = ""; // 请替换为你的 apiSecret
    public static final String apiKey = ""; // 请替换为你的 apiKey

    TtsSpeechView ttsSpeechView = new TtsSpeechView();

    //语音听写
    private static class DefaultValue
    {
        public static final String ENG_TYPE = SpeechConstant.TYPE_CLOUD;
        public static final String SPEECH_TIMEOUT = "60000";
        public static final String NET_TIMEOUT = "20000";
        public static final String LANGUAGE = "zh_cn";

        public static final String ACCENT = "mandarin";
        public static final String DOMAIN = "iat";
        public static final String VAD_BOS = "5000";
        public static final String VAD_EOS = "1800";

        public static final String RATE = "16000";
        public static final String NBEST = "1";
        public static final String WBEST = "1";
        public static final String PTT = "1";

        public static final String RESULT_TYPE = "json";
        public static final String SAVE = "0";
    }

    public ChatAITest()
    {
        // 初始化听写对象
        mIat=SpeechRecognizer.createRecognizer();
        initComponents();
        initParamMap();
    }

    private static final long serialVersionUID = 1L;

    private static final String DEF_FONT_NAME = "宋体";
    private static final int DEF_FONT_STYLE = Font.BOLD;
    private static final int DEF_FONT_SIZE = 30;
    private static final int TEXT_COUNT = 100;

    @Override
    public void actionPerformed(ActionEvent e) {
    }

    //开始按钮的设置
    private void button1MouseClicked(MouseEvent e)
    {
        setting();
        if (!mIat.isListening())
            mIat.startListening(recognizerListener);
        else
            mIat.stopListening();
    }

    //监听器类处理麦克风的行为
    private RecognizerListener recognizerListener = new RecognizerListener()
    {
        @Override
        public void onBeginOfSpeech()
        {
            util.DebugLog.Log( "onBeginOfSpeech enter" );
            textArea2.setText("听写中...");
            button1.setEnabled(false);
        }

        @Override
        public void onEndOfSpeech()
        {
            util.DebugLog.Log( "onEndOfSpeech enter" );
        }

        /**
         * 获取听写结果. 获取RecognizerResult类型的识别结果，并对结果进行累加，显示到Area里
         */
        @Override
        public void onResult(RecognizerResult results, boolean islast)
        {
            util.DebugLog.Log( "onResult enter" );

            //如果要解析json结果，请考本项目示例的 com.iflytek.util.JsonParser类
            String text = util.JsonParser.parseIatResult(results.getResultString());
//			String text = results.getResultString();
            textArea2.setText(text);
            text = textArea2.getText();
            NewQuestion = NewQuestion +text;
            if( null!=text )
            {
                int n = text.length() / TEXT_COUNT + 1;
                int fontSize = Math.max( 10, DEF_FONT_SIZE - 2*n );
                util.DebugLog.Log( "onResult new font size="+fontSize );
                int style = n>1 ? Font.PLAIN : DEF_FONT_SIZE;
                Font newFont = new Font( DEF_FONT_NAME, style, fontSize );
                textArea1.setFont( newFont );
            }

            if( islast )
            {
                iatSpeechInitUI();
                //识别完成后开始调用大模型

                //构建鉴权url  建立websocket连接
                String authorUrl = null;
                try {
                    authorUrl = getAuthUrl(hostUrl,apiKey,apiSecret);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }

                //使用OkHttpClient建立WebSocket连接
                OkHttpClient okHttpClient = new OkHttpClient.Builder().build();
                String url = authorUrl.toString().replace("http://","ws://").replace("http://","wss://");
                Request request = new Request.Builder().url(url).build();
                totalAnswer = "";   //清空结果

                //每次用户输入后，都会创建一个新的BigModelNew实例，并将其作为WebSocket的监听器
                WebSocket webSocket = okHttpClient.newWebSocket(request,new BigModeNew());   //创建的监听器
            }
        }

        @Override
        public void onVolumeChanged(int volume)
        {
            util.DebugLog.Log( "onVolumeChanged enter" );
//            if (volume == 0)
//                volume = 1;
//            else if (volume >= 6)
//                volume = 6;
//            labelWav.setIcon(new ImageIcon("res/mic_0" + volume + ".png"));
        }

        @Override
        public void onError(SpeechError error)
        {
            util.DebugLog.Log( "onError enter" );
            if (null != error){
                util.DebugLog.Log("onError Code：" + error.getErrorCode());
                textArea1.setText( error.getErrorDescription(true) );
                iatSpeechInitUI();
            }
        }

        @Override
        public void onEvent(int eventType, int arg1, int agr2, String msg)
        {
            util.DebugLog.Log( "onEvent enter" );
            //以下代码用于调试，如果出现问题可以将sid提供给讯飞开发者，用于问题定位排查
			/*if(eventType == SpeechEvent.EVENT_SESSION_ID) {
				DebugLog.Log("sid=="+msg);
			}*/
        }
    };

    /**
     * 听写结束，恢复初始状态
     */
    public void iatSpeechInitUI()
    {
        button1.setEnabled(true);
        button1.setText("开始");
    }

    private void initParamMap()
    {
        this.mParamMap.put( SpeechConstant.ENGINE_TYPE, ChatAITest.DefaultValue.ENG_TYPE );
        this.mParamMap.put( SpeechConstant.SAMPLE_RATE, ChatAITest.DefaultValue.RATE );
        this.mParamMap.put( SpeechConstant.NET_TIMEOUT, ChatAITest.DefaultValue.NET_TIMEOUT );
        this.mParamMap.put( SpeechConstant.KEY_SPEECH_TIMEOUT, ChatAITest.DefaultValue.SPEECH_TIMEOUT );

        this.mParamMap.put( SpeechConstant.LANGUAGE, ChatAITest.DefaultValue.LANGUAGE );
        this.mParamMap.put( SpeechConstant.ACCENT, ChatAITest.DefaultValue.ACCENT );
        this.mParamMap.put( SpeechConstant.DOMAIN, ChatAITest.DefaultValue.DOMAIN );
        this.mParamMap.put( SpeechConstant.VAD_BOS, ChatAITest.DefaultValue.VAD_BOS );

        this.mParamMap.put( SpeechConstant.VAD_EOS, ChatAITest.DefaultValue.VAD_EOS );
        this.mParamMap.put( SpeechConstant.ASR_NBEST, ChatAITest.DefaultValue.NBEST );
        this.mParamMap.put( SpeechConstant.ASR_WBEST, ChatAITest.DefaultValue.WBEST );
        this.mParamMap.put( SpeechConstant.ASR_PTT, ChatAITest.DefaultValue.PTT );

        this.mParamMap.put( SpeechConstant.RESULT_TYPE, ChatAITest.DefaultValue.RESULT_TYPE );
        this.mParamMap.put( SpeechConstant.ASR_AUDIO_PATH, null );
    }

    void setting()
    {
        final String engType = this.mParamMap.get(SpeechConstant.ENGINE_TYPE);

        for( Map.Entry<String, String> entry : this.mParamMap.entrySet() ){
            mIat.setParameter( entry.getKey(), entry.getValue() );
        }

        //本地识别时设置资源，并启动引擎
        if( SpeechConstant.TYPE_LOCAL.equals(engType) ){
            //启动合成引擎
            mIat.setParameter( ResourceUtil.ENGINE_START, SpeechConstant.ENG_ASR );

            //设置资源路径
            final String rate = this.mParamMap.get( SpeechConstant.SAMPLE_RATE );
            final String tag = rate.equals("16000") ? "16k" : "8k";
            String curPath = System.getProperty("user.dir");
            util.DebugLog.Log( "Current path="+curPath );
            String resPath = ResourceUtil.generateResourcePath( curPath+"/asr/common.jet" )
                    + ";" + ResourceUtil.generateResourcePath( curPath+"/asr/src_"+tag+".jet" );
            System.out.println( "resPath="+resPath );
            mIat.setParameter( ResourceUtil.ASR_RES_PATH, resPath );
        }// end of if is TYPE_LOCAL

    }

    //构建鉴权URL,并返回最终的URL
    public static String getAuthUrl(String hostUrl, String apiKey, String apiSecret) throws Exception {
        URL url = new URL(hostUrl);
        // 时间
        SimpleDateFormat format = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("GMT"));
        String date = format.format(new Date());
        // 拼接
        String preStr = "host: " + url.getHost() + "\n" +
                "date: " + date + "\n" +
                "GET " + url.getPath() + " HTTP/1.1";
        // System.err.println(preStr);
        // SHA256加密
        Mac mac = Mac.getInstance("hmacsha256");
        SecretKeySpec spec = new SecretKeySpec(apiSecret.getBytes(StandardCharsets.UTF_8), "hmacsha256");
        mac.init(spec);

        byte[] hexDigits = mac.doFinal(preStr.getBytes(StandardCharsets.UTF_8));
        // Base64加密
        String sha = Base64.getEncoder().encodeToString(hexDigits);
        // System.err.println(sha);
        // 拼接
        String authorization = String.format("api_key=\"%s\", algorithm=\"%s\", headers=\"%s\", signature=\"%s\"", apiKey, "hmac-sha256", "host date request-line", sha);
        // 拼接地址
        HttpUrl httpUrl = Objects.requireNonNull(HttpUrl.parse("https://" + url.getHost() + url.getPath())).newBuilder().//
                addQueryParameter("authorization", Base64.getEncoder().encodeToString(authorization.getBytes(StandardCharsets.UTF_8))).//
                addQueryParameter("date", date).//
                addQueryParameter("host", url.getHost()).//
                build();

//         System.err.println(httpUrl.toString());      //鉴权得到url
        return httpUrl.toString();
    }

    //websocket监听器实现对websocket动作的回调处理
    private class BigModeNew extends WebSocketListener
    {
        // 地址与鉴权信息  https://spark-api.xf-yun.com/v1.1/chat   1.5地址  domain参数为general
        // 地址与鉴权信息  https://spark-api.xf-yun.com/v2.1/chat   2.0地址  domain参数为generalv2

        private Boolean wsCloseFlag;    //是否关闭连接的标志

        //Google的Gson库实例，用于JSON解析
        public Gson gson = new Gson();

        public static List<RoleContent> historyList = new ArrayList<>();    // 对话历史存储集合

        public static boolean canAddHistory()
        {  // 由于历史记录最大上线1.2W左右，需要判断是能能加入历史
            int history_length=0;
            for(RoleContent temp:historyList)
            {
                history_length=history_length+temp.content.length();
            }
            if(history_length>12000){
                historyList.remove(0);
                historyList.remove(1);
                historyList.remove(2);
                historyList.remove(3);
                historyList.remove(4);
                return false;
            }else{
                return true;
            }
        }

        // 线程来发送音频与参数
        class MyThread extends Thread
        {
            private WebSocket webSocket;        //在WebSocket连接建立后发送消息

            public MyThread(WebSocket webSocket) {
                this.webSocket = webSocket;
            }

            //构建一个JSON请求，包含头部信息、参数、负载，并发送给服务器
            public void run()
            {
                try {
                    JSONObject requestJson=new JSONObject();

                    JSONObject header=new JSONObject();  // header参数
                    header.put("app_id",appid);
                    header.put("uid", UUID.randomUUID().toString().substring(0, 10));

                    JSONObject parameter=new JSONObject(); // parameter参数
                    JSONObject chat=new JSONObject();
                    chat.put("domain","generalv2");
                    chat.put("temperature",0.5);
                    chat.put("max_tokens",4096);
                    parameter.put("chat",chat);

                    JSONObject payload=new JSONObject(); // payload参数
                    JSONObject message=new JSONObject();
                    JSONArray text=new JSONArray();

                    // 历史问题获取
                    if(historyList.size()>0){
                        for(RoleContent tempRoleContent:historyList){
                            text.add(JSON.toJSON(tempRoleContent));
                        }
                    }

                    // 最新问题
                    RoleContent roleContent=new RoleContent();
                    roleContent.role="user";
                    roleContent.content=NewQuestion;
                    text.add(JSON.toJSON(roleContent));
                    historyList.add(roleContent);

                    message.put("text",text);
                    payload.put("message",message);

                    requestJson.put("header",header);
                    requestJson.put("parameter",parameter);
                    requestJson.put("payload",payload);
                    // System.err.println(requestJson);     // 可以打印看每次的传参明细
                    webSocket.send(requestJson.toString());
                    // 等待服务端返回完毕后关闭
                    while (true) {
                        // System.err.println(wsCloseFlag + "---");
                        Thread.sleep(200);
                        if (wsCloseFlag) {
                            break;
                        }
                    }
                    webSocket.close(1000, "");
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        //当WebSocket连接成功时调用，启动MyThread发送消息
        @Override
        public void onOpen(WebSocket webSocket, Response response) {
            super.onOpen(webSocket, response);
            System.out.print("大模型：");
            wsCloseFlag = false;
            MyThread myThread = new MyThread(webSocket);
            myThread.start();
        }

        //当接收到服务器消息时调用，解析JSON响应，处理大模型的回答，并更新对话历史
        @Override
        public void onMessage(WebSocket webSocket, String text) {
            // System.out.println(userId + "用来区分那个用户的结果" + text);
            JsonParse myJsonParse = gson.fromJson(text, JsonParse.class);
            if (myJsonParse.header.code != 0) {
                System.out.println("发生错误，错误码为：" + myJsonParse.header.code);
                System.out.println("本次请求的sid为：" + myJsonParse.header.sid);
                webSocket.close(1000, "");
            }
            List<Text> textList = myJsonParse.payload.choices.text;
            for (Text temp : textList) {
                System.out.print(temp.content);
                textArea1.append(temp.content);
                totalAnswer = totalAnswer + temp.content;
            }

            if (myJsonParse.header.status == 2) {
                // 可以关闭连接，释放资源
                System.out.println();
                System.out.println("*************************************************************************************");
                if(canAddHistory()){
                    RoleContent roleContent=new RoleContent();
                    roleContent.setRole("assistant");
                    roleContent.setContent(totalAnswer);
                    historyList.add(roleContent);
                }else{
                    historyList.remove(0);
                    RoleContent roleContent=new RoleContent();
                    roleContent.setRole("assistant");
                    roleContent.setContent(totalAnswer);
                    historyList.add(roleContent);
                }
                wsCloseFlag = true;
                ttsSpeechView.TtsPlayVoice(totalAnswer);
            }
        }

        @Override
        public void onFailure(WebSocket webSocket, Throwable t, Response response) {
            super.onFailure(webSocket, t, response);
            try {
                if (null != response) {
                    int code = response.code();
                    System.out.println("onFailure code:" + code);
                    System.out.println("onFailure body:" + response.body().string());
                    if (101 != code) {
                        System.out.println("connection failed");
                        System.exit(0);
                    }
                }
            } catch (IOException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }

        //返回的json结果拆解
        class JsonParse {
            Header header;
            Payload payload;
        }

        class Header {
            int code;
            int status;
            String sid;
        }

        class Payload {
            Choices choices;
        }

        class Choices {
            List<Text> text;
        }

        class Text {
            String role;
            String content;
        }

        class RoleContent
        {
            String role;
            String content;

            public String getRole() {
                return role;
            }

            public void setRole(String role) {
                this.role = role;
            }

            public String getContent() {
                return content;
            }

            public void setContent(String content) {
                this.content = content;
            }
        }
    }

    public static void main(String[] args)
    {
        StringBuffer param = new StringBuffer();
        param.append( "appid=" + appid);
        SpeechUtility.createUtility(param.toString());
        JDialog chatAITest = new ChatAITest();
        chatAITest.setVisible(true);
        chatAITest.setAlwaysOnTop(true);
        chatAITest.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
    }

    //关闭按钮设置
    private void thisWindowClosed(WindowEvent e) {
        System.exit(0);
    }

    private void initComponents() {
        // JFormDesigner - Component initialization - DO NOT MODIFY  //GEN-BEGIN:initComponents  @formatter:off
        panel1 = new JPanel();
        scrollPane1 = new JScrollPane();
        textArea1 = new JTextArea();
        panel2 = new JPanel();
        scrollPane2 = new JScrollPane();
        textArea2 = new JTextArea();
        button1 = new JButton();

        //======== this ========
        setTitle("AI\u8bed\u97f3\u804a\u5929");
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                thisWindowClosed(e);
            }
        });
        var contentPane = getContentPane();
        contentPane.setLayout(new BorderLayout());

        //======== panel1 ========
        {
            panel1.setLayout(new BorderLayout());

            //======== scrollPane1 ========
            {

                //---- textArea1 ----
                textArea1.setForeground(Color.pink);
                textArea1.setFont(new Font("\u9ed1\u4f53", Font.BOLD, 16));
                textArea1.setLineWrap(true);
                textArea1.setEnabled(false);
                scrollPane1.setViewportView(textArea1);
            }
            panel1.add(scrollPane1, BorderLayout.CENTER);
        }
        contentPane.add(panel1, BorderLayout.CENTER);

        //======== panel2 ========
        {
            panel2.setLayout(new BorderLayout());

            //======== scrollPane2 ========
            {

                //---- textArea2 ----
                textArea2.setForeground(Color.green);
                textArea2.setFont(new Font("\u9ed1\u4f53", Font.BOLD, 14));
                textArea2.setEnabled(false);
                scrollPane2.setViewportView(textArea2);
            }
            panel2.add(scrollPane2, BorderLayout.CENTER);

            //---- button1 ----
            button1.setText("\u5f00\u59cb");
            button1.setFont(new Font("\u9ed1\u4f53", Font.BOLD, 20));
            button1.setForeground(Color.cyan);
            button1.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    button1MouseClicked(e);
                }
            });
            panel2.add(button1, BorderLayout.LINE_END);
        }
        contentPane.add(panel2, BorderLayout.PAGE_END);
        setSize(555, 420);
        setLocationRelativeTo(getOwner());
        // JFormDesigner - End of component initialization  //GEN-END:initComponents  @formatter:on
    }

    // JFormDesigner - Variables declaration - DO NOT MODIFY  //GEN-BEGIN:variables  @formatter:off
    private JPanel panel1;
    private JScrollPane scrollPane1;
    private JTextArea textArea1;
    private JPanel panel2;
    private JScrollPane scrollPane2;
    private JTextArea textArea2;
    private JButton button1;
    // JFormDesigner - End of variables declaration  //GEN-END:variables  @formatter:on
}
