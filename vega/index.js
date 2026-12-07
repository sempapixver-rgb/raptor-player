import {AppRegistry, LogBox, Text, TextInput} from 'react-native';
import {App} from './src/App';
import {name as appName} from './app.json';

LogBox.ignoreAllLogs();

/**
 * O runtime da Vega aplica a escala de fonte do sistema por cima de um layout
 * medido em dp (960x540 no canvas de 1080p). Com fontScale 2 o texto dobra de
 * tamanho enquanto os paineis continuam em dp, e as frases passam das bordas.
 * O Fire OS desenha o texto em tamanho fixo; aqui desligamos o ajuste
 * automatico em todo Text/TextInput para manter a mesma proporcao do desenho.
 */
const noFontScale = {allowFontScaling: false};
Text.defaultProps = {...(Text.defaultProps || {}), ...noFontScale};
TextInput.defaultProps = {...(TextInput.defaultProps || {}), ...noFontScale};

AppRegistry.registerComponent(appName, () => App);
