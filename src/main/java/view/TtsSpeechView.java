/**
 * @Title chatAI
 * @Package view
 * @author Penghui Lei
 * @date 2024/5/19
 * @version 11.0
 */
package view;

import com.iflytek.cloud.speech.*;
import util.DebugLog;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

//语音合成类
public class TtsSpeechView implements ActionListener
{
    // 语音合成对象
    private SpeechSynthesizer mTts;

    private Map<String, String[]> mVoiceMap = new LinkedHashMap<String, String[]>();
    private Map<String, String> mParamMap = new HashMap<String, String>();

    public TtsSpeechView()
    {
        // 初始化合成对象
        mTts = SpeechSynthesizer.createSynthesizer();

        initVoiceMap();
        initParamMap();
    }

    private static class DefaultValue{
        public static final String ENG_TYPE = SpeechConstant.TYPE_CLOUD;
        public static final String VOICE = "小燕";
        public static final String BG_SOUND = "0";
        public static final String SPEED = "50";
        public static final String PITCH = "50";
        public static final String VOLUME = "50";
        public static final String SAVE = "0";
    }

    //实现语音合成过程中的回调方法
    private SynthesizerListener mSynListener = new SynthesizerListener() {
        @Override
        public void onSpeakBegin() {
        }

        @Override
        public void onBufferProgress(int progress, int beginPos, int endPos, String info) {
        }

        @Override
        public void onSpeakPaused() {
        }

        @Override
        public void onSpeakResumed() {
        }

        @Override
        public void onSpeakProgress(int progress, int beginPos, int endPos) {
            DebugLog.Log("onSpeakProgress enter progress:" + progress
                    + ",beginPos:" + beginPos + ",endPos:" + endPos);
            DebugLog.Log( "onSpeakProgress leave" );
        }

        @Override
        public void onCompleted(SpeechError error) {
        }


        @Override
        public void onEvent(int eventType, int arg1, int arg2, int arg3, Object obj1, Object obj2) {
        }
    };

    //初始化发音人镜像表，云端对应的本地
    //为了查找本地资源方便，请把资源文件置为发音人参数+.jet，如“xiaoyan.jet”
    void initVoiceMap(){
        mVoiceMap.clear();
        String[] names = null;

        names = new String[2];
        names[0] = names[1] = "xiaoyan";
        this.mVoiceMap.put( "小燕", names );	//小燕

        names = new String[2];
        names[0] = names[1] = "xiaoyu";
        this.mVoiceMap.put( "小宇", names );	//小宇

        names = new String[2];
        names[0] = "vixf"; names[1] = "xiaofeng";
        this.mVoiceMap.put( "小峰", names );	//小峰

        names = new String[2];
        names[0] = "vixm"; names[1] = "xiaomei";
        this.mVoiceMap.put( "小梅", names );	//小梅

        names = new String[2];
        names[0] = "vixr"; names[1] = "xiaorong";
        this.mVoiceMap.put( "小蓉", names );	//小蓉

        names = new String[2];
        names[0] = names[1] = "catherine";
        this.mVoiceMap.put( "凯瑟琳", names );	//凯瑟琳
    }

    void setting(){
        final String engType = this.mParamMap.get(SpeechConstant.ENGINE_TYPE);
        String voiceName = null;

        for( Map.Entry<String, String> entry : this.mParamMap.entrySet() ){
            String value = entry.getValue();
            if( SpeechConstant.VOICE_NAME.equals(entry.getKey()) ){
                String[] names = this.mVoiceMap.get( entry.getValue() );
                voiceName = value = SpeechConstant.TYPE_CLOUD.equals(engType) ? names[0] : names[1];
            }

            mTts.setParameter( entry.getKey(), value );
        }

        //本地合成时设置资源，并启动引擎
        if( SpeechConstant.TYPE_LOCAL.equals(engType) ){
            //启动合成引擎
            mTts.setParameter( ResourceUtil.ENGINE_START, SpeechConstant.ENG_TTS );
            //设置资源路径
            String curPath = System.getProperty("user.dir");
//            DebugLog.Log( "Current path="+curPath );
            String resPath = ResourceUtil.generateResourcePath( curPath+"/tts/common.jet" )
                    + ";" + ResourceUtil.generateResourcePath( curPath+"/tts/"+voiceName+".jet" );
            System.out.println( "resPath="+resPath );
            mTts.setParameter( ResourceUtil.TTS_RES_PATH, resPath );
        }// end of if is TYPE_LOCAL

        //启用合成音频流事件，不需要时，不用设置此参数
        mTts.setParameter( SpeechConstant.TTS_BUFFER_EVENT, "1" );
    }// end of function setting

    private void initParamMap(){
        this.mParamMap.put( SpeechConstant.ENGINE_TYPE, DefaultValue.ENG_TYPE );
        this.mParamMap.put( SpeechConstant.VOICE_NAME, DefaultValue.VOICE );
        this.mParamMap.put( SpeechConstant.BACKGROUND_SOUND, DefaultValue.BG_SOUND );
        this.mParamMap.put( SpeechConstant.SPEED, DefaultValue.SPEED );
        this.mParamMap.put( SpeechConstant.PITCH, DefaultValue.PITCH );
        this.mParamMap.put( SpeechConstant.VOLUME, DefaultValue.VOLUME );
        this.mParamMap.put( SpeechConstant.TTS_AUDIO_PATH, null );
    }

    public void TtsPlayVoice(String mText)
    {
        mTts.startSpeaking(mText, mSynListener);
    }

    @Override
    public void actionPerformed(ActionEvent e)
    {
        setting();
    }

}
